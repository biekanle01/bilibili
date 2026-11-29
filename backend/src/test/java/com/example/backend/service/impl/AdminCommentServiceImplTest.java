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
import com.example.backend.vo.AdminCommentDetailVO;
import com.example.backend.vo.AdminCommentListVO;
import com.example.backend.vo.AdminCommentOperationVO;
import com.example.backend.vo.PageResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminCommentServiceImplTest {

    @Mock
    private AdminCommentMapper adminCommentMapper;

    @Mock
    private AdminCommentOperationMapper operationMapper;

    @Mock
    private VideoCommentMentionMapper mentionMapper;

    @InjectMocks
    private AdminCommentServiceImpl service;

    @Test
    void pageComments_shouldMapRowsAndEscapeKeyword() {
        AdminCommentQuery query = new AdminCommentQuery();
        query.setPage(2);
        query.setSize(10);
        query.setKeyword(" 100% _  ");
        query.setStatus("ACTIVE");
        query.setSort("asc");
        when(adminCommentMapper.countComments(isNull(), isNull(), isNull(),
                eq("100/% /_"), eq("ACTIVE"))).thenReturn(21L);
        when(adminCommentMapper.selectCommentPage(isNull(), isNull(), isNull(),
                eq("100/% /_"), eq("ACTIVE"), eq(true), eq(10L), eq(10)))
                .thenReturn(List.of(activeRow()));

        PageResult<AdminCommentListVO> result = service.pageComments(query);

        assertThat(result.total()).isEqualTo(21);
        assertThat(result.page()).isEqualTo(2);
        assertThat(result.hasMore()).isTrue();
        assertThat(result.list()).hasSize(1);
        assertThat(result.list().get(0).id()).isEqualTo("5");
        assertThat(result.list().get(0).nickname()).isEqualTo("评论者");
        assertThat(result.list().get(0).deleted()).isFalse();
    }

    @Test
    void pageComments_shouldReturnEmptyWhenTotalZero() {
        AdminCommentQuery query = new AdminCommentQuery();
        when(adminCommentMapper.countComments(any(), any(), any(), any(), any())).thenReturn(0L);

        PageResult<AdminCommentListVO> result = service.pageComments(query);

        assertThat(result.list()).isEmpty();
        assertThat(result.total()).isZero();
        verify(adminCommentMapper, never()).selectCommentPage(any(), any(), any(), any(), any(),
                anyBoolean(), anyLong(), anyInt());
    }

    @Test
    void getComment_shouldIncludeParentAndReplies() {
        when(adminCommentMapper.selectCommentDetail(5L)).thenReturn(activeRow());
        AdminCommentRow parent = activeRow();
        parent.setId(3L);
        parent.setNickname("被回复者");
        parent.setContent("父评论");
        when(adminCommentMapper.selectCommentDetail(3L)).thenReturn(parent);
        AdminCommentRow reply = activeRow();
        reply.setId(6L);
        reply.setContent("回复内容");
        when(adminCommentMapper.selectReplies(5L, 50)).thenReturn(List.of(reply));

        AdminCommentDetailVO detail = service.getComment(5L);

        assertThat(detail.id()).isEqualTo("5");
        assertThat(detail.parent()).isNotNull();
        assertThat(detail.parent().id()).isEqualTo("3");
        assertThat(detail.replies()).hasSize(1);
        assertThat(detail.replies().get(0).id()).isEqualTo("6");
    }

    @Test
    void getComment_shouldReturnNotFound() {
        when(adminCommentMapper.selectCommentDetail(99L)).thenReturn(null);

        assertThatThrownBy(() -> service.getComment(99L))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void deleteComment_shouldLogicallyDeleteAndRecordOperator() {
        when(adminCommentMapper.selectCommentDetail(5L)).thenReturn(activeRow());
        when(adminCommentMapper.logicalDelete(5L)).thenReturn(1);

        service.deleteComment(5L, 66L, new AdminDeleteCommentRequest(" 包含违规内容 "));

        verify(adminCommentMapper).logicalDelete(5L);
        verify(mentionMapper).deleteByCommentId(5L);
        ArgumentCaptor<AdminCommentOperation> captor =
                ArgumentCaptor.forClass(AdminCommentOperation.class);
        verify(operationMapper).insert(captor.capture());
        AdminCommentOperation operation = captor.getValue();
        assertThat(operation.getCommentId()).isEqualTo(5L);
        assertThat(operation.getVideoId()).isEqualTo(9L);
        assertThat(operation.getContentType()).isEqualTo("COMMENT");
        assertThat(operation.getAction()).isEqualTo("DELETE");
        assertThat(operation.getReason()).isEqualTo("包含违规内容");
        assertThat(operation.getOperatorUserId()).isEqualTo(66L);
    }

    @Test
    void deleteComment_shouldRejectAlreadyDeleted() {
        AdminCommentRow row = activeRow();
        row.setIsDeleted(1);
        when(adminCommentMapper.selectCommentDetail(5L)).thenReturn(row);

        assertThatThrownBy(() -> service.deleteComment(5L, 66L,
                new AdminDeleteCommentRequest("原因")))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.CONFLICT);
        verify(adminCommentMapper, never()).logicalDelete(anyLong());
    }

    @Test
    void deleteComment_shouldRejectMissingComment() {
        when(adminCommentMapper.selectCommentDetail(5L)).thenReturn(null);

        assertThatThrownBy(() -> service.deleteComment(5L, 66L,
                new AdminDeleteCommentRequest("原因")))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void listOperations_shouldMapOperatorInfo() {
        when(adminCommentMapper.selectCommentDetail(5L)).thenReturn(activeRow());
        AdminCommentOperationRow row = new AdminCommentOperationRow();
        row.setId(1L);
        row.setCommentId(5L);
        row.setContentType("COMMENT");
        row.setAction("DELETE");
        row.setReason("包含违规内容");
        row.setOperatorUserId(66L);
        row.setOperatorNickname("管理员");
        row.setCreatedAt(LocalDateTime.of(2026, 11, 29, 12, 0));
        when(operationMapper.selectByCommentId(5L)).thenReturn(List.of(row));

        List<AdminCommentOperationVO> operations = service.listOperations(5L);

        assertThat(operations).hasSize(1);
        assertThat(operations.get(0).operatorId()).isEqualTo("66");
        assertThat(operations.get(0).operatorNickname()).isEqualTo("管理员");
        assertThat(operations.get(0).action()).isEqualTo("DELETE");
    }

    private AdminCommentRow activeRow() {
        AdminCommentRow row = new AdminCommentRow();
        row.setId(5L);
        row.setVideoId(9L);
        row.setVideoTitle("视频标题");
        row.setUserId(7L);
        row.setUsername("user7");
        row.setNickname("评论者");
        row.setParentId(3L);
        row.setContent("违规评论内容");
        row.setIsDeleted(0);
        row.setCreatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
        return row;
    }
}
