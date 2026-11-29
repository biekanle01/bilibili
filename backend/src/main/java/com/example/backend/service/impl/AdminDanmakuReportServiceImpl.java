package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.DanmakuReportStatus;
import com.example.backend.common.ErrorCode;
import com.example.backend.dto.AdminDanmakuReportRow;
import com.example.backend.dto.DanmakuReportQuery;
import com.example.backend.dto.ReviewDanmakuReportRequest;
import com.example.backend.mapper.VideoDanmakuMapper;
import com.example.backend.mapper.VideoDanmakuReportMapper;
import com.example.backend.service.AdminDanmakuReportService;
import com.example.backend.vo.AdminDanmakuReportVO;
import com.example.backend.vo.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 管理员弹幕举报审核实现。
 */
@Service
@RequiredArgsConstructor
public class AdminDanmakuReportServiceImpl implements AdminDanmakuReportService {

    private static final String REPORT_NOT_FOUND = "举报记录不存在";
    private static final String ALREADY_REVIEWED = "该举报已完成审核，请刷新后查看";
    private static final String INVALID_RESULT = "result: 审核结果仅支持 APPROVED、REJECTED";
    private static final int MAX_NOTE_LENGTH = 500;

    private final VideoDanmakuReportMapper reportMapper;
    private final VideoDanmakuMapper danmakuMapper;

    @Override
    public PageResult<AdminDanmakuReportVO> pageReports(DanmakuReportQuery query) {
        String status = normalize(query.getStatus());
        String reason = normalize(query.getReason());
        String keyword = normalize(query.getKeyword());
        String escapedKeyword = keyword == null ? null : escapeLike(keyword);

        long total = reportMapper.countReports(status, reason, escapedKeyword);
        int page = query.getPage();
        int size = query.getSize();
        if (total == 0) {
            return new PageResult<>(List.of(), page, size, 0, false);
        }
        long offset = (long) (page - 1) * size;
        List<AdminDanmakuReportVO> list = reportMapper
                .selectReportPage(status, reason, escapedKeyword, offset, size)
                .stream()
                .map(this::toVO)
                .toList();
        boolean hasMore = (long) page * size < total;
        return new PageResult<>(list, page, size, total, hasMore);
    }

    @Override
    public AdminDanmakuReportVO getReport(long id) {
        return toVO(requireReport(id));
    }

    @Override
    @Transactional
    public AdminDanmakuReportVO review(long id, long reviewerUserId, ReviewDanmakuReportRequest request) {
        String targetStatus = parseTargetStatus(request.result());
        String note = normalizeNote(request.note());

        AdminDanmakuReportRow current = requireReport(id);
        if (!DanmakuReportStatus.PENDING.name().equals(current.getStatus())) {
            throw new BusinessException(ErrorCode.REPORT_ALREADY_REVIEWED, ALREADY_REVIEWED);
        }

        // 带 status = PENDING 条件的原子更新：并发审核时只有一个事务能成功
        int updated = reportMapper.reviewReport(
                id, targetStatus, reviewerUserId, note, LocalDateTime.now());
        if (updated == 0) {
            throw new BusinessException(ErrorCode.REPORT_ALREADY_REVIEWED, ALREADY_REVIEWED);
        }

        if (DanmakuReportStatus.APPROVED.name().equals(targetStatus) && current.getDanmakuId() != null) {
            // 复用现有弹幕删除规范（逻辑删除）；已删除时该操作幂等，不会重复破坏数据
            danmakuMapper.deleteById(current.getDanmakuId());
        }

        AdminDanmakuReportRow reviewed = reportMapper.selectReportDetail(id);
        return toVO(reviewed == null ? current : reviewed);
    }

    private AdminDanmakuReportRow requireReport(long id) {
        AdminDanmakuReportRow row = reportMapper.selectReportDetail(id);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, REPORT_NOT_FOUND);
        }
        return row;
    }

    private String parseTargetStatus(String result) {
        String normalized = normalize(result);
        if (DanmakuReportStatus.APPROVED.name().equals(normalized)
                || DanmakuReportStatus.REJECTED.name().equals(normalized)) {
            return normalized;
        }
        throw new BusinessException(ErrorCode.BAD_REQUEST, INVALID_RESULT);
    }

    private String normalizeNote(String note) {
        String trimmed = normalize(note);
        if (trimmed != null && trimmed.length() > MAX_NOTE_LENGTH) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "note: 审核备注不能超过 500 个字符");
        }
        return trimmed;
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * 转义 LIKE 通配符，使用 '/' 作为转义符，与视频搜索保持一致。
     */
    private String escapeLike(String value) {
        return value.replace("/", "//")
                .replace("%", "/%")
                .replace("_", "/_");
    }

    private AdminDanmakuReportVO toVO(AdminDanmakuReportRow row) {
        return new AdminDanmakuReportVO(
                Objects.toString(row.getId(), null),
                Objects.toString(row.getDanmakuId(), null),
                Objects.toString(row.getReporterUserId(), null),
                row.getReporterNickname(),
                row.getReporterAvatarUrl(),
                row.getDanmakuContent(),
                Objects.toString(row.getDanmakuUserId(), null),
                row.getDanmakuDeleted() != null && row.getDanmakuDeleted() != 0,
                Objects.toString(row.getVideoId(), null),
                row.getVideoTitle(),
                row.getVideoCoverUrl(),
                row.getReason(),
                row.getDescription(),
                row.getStatus(),
                row.getCreatedAt(),
                Objects.toString(row.getReviewerUserId(), null),
                row.getReviewerNickname(),
                row.getReviewedAt(),
                row.getReviewNote());
    }
}
