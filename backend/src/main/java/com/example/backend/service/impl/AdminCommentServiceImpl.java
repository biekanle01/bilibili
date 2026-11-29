package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.dto.AdminCommentOperationRow;
import com.example.backend.dto.AdminCommentQuery;
import com.example.backend.dto.AdminCommentRow;
import com.example.backend.dto.AdminDeleteCommentRequest;
import com.example.backend.entity.AdminCommentOperation;
import com.example.backend.mapper.AdminCommentMapper;
import com.example.backend.mapper.AdminCommentOperationMapper;
import com.example.backend.mapper.VideoCommentMentionMapper;
import com.example.backend.service.AdminCommentService;
import com.example.backend.vo.AdminCommentContextVO;
import com.example.backend.vo.AdminCommentDetailVO;
import com.example.backend.vo.AdminCommentListVO;
import com.example.backend.vo.AdminCommentOperationVO;
import com.example.backend.vo.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * 管理员评论管理实现：联表查询、上下文详情、逻辑删除与操作记录。
 */
@Service
@RequiredArgsConstructor
public class AdminCommentServiceImpl implements AdminCommentService {

    private static final String COMMENT_NOT_FOUND = "评论不存在";
    private static final String COMMENT_ALREADY_DELETED = "该评论已删除，请刷新后查看";
    private static final String DELETED_AUTHOR = "已注销用户";
    private static final String CONTENT_TYPE_COMMENT = "COMMENT";
    private static final String ACTION_DELETE = "DELETE";
    private static final int REPLY_LIMIT = 50;

    private final AdminCommentMapper adminCommentMapper;
    private final AdminCommentOperationMapper operationMapper;
    private final VideoCommentMentionMapper mentionMapper;

    @Override
    public PageResult<AdminCommentListVO> pageComments(AdminCommentQuery query) {
        String keyword = normalize(query.getKeyword());
        String escapedKeyword = keyword == null ? null : escapeLike(keyword);
        String status = normalize(query.getStatus());

        long total = adminCommentMapper.countComments(
                query.getCommentId(), query.getUserId(), query.getVideoId(), escapedKeyword, status);
        int page = query.getPage();
        int size = query.getSize();
        if (total == 0) {
            return new PageResult<>(List.of(), page, size, 0, false);
        }

        long offset = (long) (page - 1) * size;
        boolean sortAsc = "asc".equals(query.getSort());
        List<AdminCommentListVO> list = adminCommentMapper
                .selectCommentPage(query.getCommentId(), query.getUserId(), query.getVideoId(),
                        escapedKeyword, status, sortAsc, offset, size)
                .stream()
                .map(this::toListVO)
                .toList();
        boolean hasMore = (long) page * size < total;
        return new PageResult<>(list, page, size, total, hasMore);
    }

    @Override
    public AdminCommentDetailVO getComment(long id) {
        AdminCommentRow row = requireComment(id);
        AdminCommentContextVO parent = null;
        if (row.getParentId() != null) {
            AdminCommentRow parentRow = adminCommentMapper.selectCommentDetail(row.getParentId());
            parent = parentRow == null ? null : toContextVO(parentRow);
        }
        List<AdminCommentContextVO> replies = adminCommentMapper
                .selectReplies(id, REPLY_LIMIT)
                .stream()
                .map(this::toContextVO)
                .toList();
        return new AdminCommentDetailVO(
                String.valueOf(row.getId()),
                row.getContent(),
                String.valueOf(row.getUserId()),
                displayName(row),
                row.getAvatarUrl(),
                String.valueOf(row.getVideoId()),
                row.getVideoTitle(),
                isDeleted(row),
                row.getCreatedAt(),
                parent,
                replies);
    }

    @Override
    @Transactional
    public void deleteComment(long commentId, long operatorUserId, AdminDeleteCommentRequest request) {
        AdminCommentRow row = requireComment(commentId);
        if (isDeleted(row)) {
            throw new BusinessException(ErrorCode.CONFLICT, COMMENT_ALREADY_DELETED);
        }
        String reason = normalize(request.reason());
        if (reason == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "reason: 请填写删除原因");
        }

        // 条件更新复用现有逻辑删除规范，并发删除时仅一个事务能成功
        int updated = adminCommentMapper.logicalDelete(commentId);
        if (updated == 0) {
            throw new BusinessException(ErrorCode.CONFLICT, COMMENT_ALREADY_DELETED);
        }

        AdminCommentOperation operation = new AdminCommentOperation();
        operation.setCommentId(commentId);
        operation.setVideoId(row.getVideoId());
        operation.setContentType(CONTENT_TYPE_COMMENT);
        operation.setAction(ACTION_DELETE);
        operation.setReason(reason);
        operation.setOperatorUserId(operatorUserId);
        operationMapper.insert(operation);

        // 与普通用户删除一致，清理评论 @ 提及关系，避免残留失效关联
        mentionMapper.deleteByCommentId(commentId);
    }

    @Override
    public List<AdminCommentOperationVO> listOperations(long commentId) {
        requireComment(commentId);
        return operationMapper.selectByCommentId(commentId).stream()
                .map(this::toOperationVO)
                .toList();
    }

    private AdminCommentRow requireComment(long id) {
        AdminCommentRow row = adminCommentMapper.selectCommentDetail(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, COMMENT_NOT_FOUND);
        }
        return row;
    }

    private AdminCommentListVO toListVO(AdminCommentRow row) {
        return new AdminCommentListVO(
                String.valueOf(row.getId()),
                row.getContent(),
                String.valueOf(row.getUserId()),
                displayName(row),
                String.valueOf(row.getVideoId()),
                row.getVideoTitle(),
                row.getParentId() == null ? null : String.valueOf(row.getParentId()),
                isDeleted(row),
                row.getCreatedAt());
    }

    private AdminCommentContextVO toContextVO(AdminCommentRow row) {
        return new AdminCommentContextVO(
                String.valueOf(row.getId()),
                String.valueOf(row.getUserId()),
                displayName(row),
                row.getContent(),
                isDeleted(row),
                row.getCreatedAt());
    }

    private AdminCommentOperationVO toOperationVO(AdminCommentOperationRow row) {
        return new AdminCommentOperationVO(
                String.valueOf(row.getId()),
                String.valueOf(row.getCommentId()),
                row.getContentType(),
                row.getAction(),
                row.getReason(),
                String.valueOf(row.getOperatorUserId()),
                row.getOperatorNickname(),
                row.getCreatedAt());
    }

    private boolean isDeleted(AdminCommentRow row) {
        return row.getIsDeleted() != null && row.getIsDeleted() != 0;
    }

    private String displayName(AdminCommentRow row) {
        if (row.getNickname() != null && !row.getNickname().isBlank()) {
            return row.getNickname();
        }
        if (row.getUsername() != null && !row.getUsername().isBlank()) {
            return row.getUsername();
        }
        return DELETED_AUTHOR;
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * 转义 LIKE 通配符，使用 '/' 作为转义符，与视频/举报搜索保持一致。
     */
    private String escapeLike(String value) {
        return value.replace("/", "//")
                .replace("%", "/%")
                .replace("_", "/_");
    }
}
