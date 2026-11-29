package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.CommentPageQuery;
import com.example.backend.dto.CreateCommentRequest;
import com.example.backend.dto.UpdateCommentRequest;
import com.example.backend.service.CommentService;
import com.example.backend.vo.CommentVO;
import com.example.backend.vo.PageResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 视频评论接口：列表匿名可读，发表与删除需登录。
 */
@RestController
@Validated
@RequiredArgsConstructor
@Tag(name = "comment", description = "视频评论")
public class CommentController {

    private final CommentService commentService;

    @GetMapping("/api/videos/{videoId}/comments")
    @Operation(operationId = "listComments", summary = "分页查询视频评论")
    public ApiResponse<PageResult<CommentVO>> listComments(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            @Valid @ParameterObject @ModelAttribute CommentPageQuery query,
            Authentication authentication) {
        return ApiResponse.ok(commentService.pageComments(videoId, query.getPage(), query.getSize(),
                currentUserIdOrNull(authentication)));
    }

    @PostMapping("/api/videos/{videoId}/comments")
    @Operation(operationId = "createComment", summary = "发表评论")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<CommentVO> createComment(
            @PathVariable @Positive(message = "videoId 必须为正整数") long videoId,
            @Valid @RequestBody CreateCommentRequest request,
            Authentication authentication) {
        long userId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(commentService.createComment(videoId, userId, request));
    }

    @PatchMapping("/api/comments/{commentId}")
    @Operation(operationId = "updateComment", summary = "编辑本人评论")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<CommentVO> updateComment(
            @PathVariable @Positive(message = "commentId 必须为正整数") long commentId,
            @Valid @RequestBody UpdateCommentRequest request,
            Authentication authentication) {
        long userId = Long.parseLong(authentication.getName());
        return ApiResponse.ok(commentService.updateComment(commentId, userId, request));
    }

    @DeleteMapping("/api/comments/{commentId}")
    @Operation(operationId = "deleteComment", summary = "删除本人评论")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> deleteComment(
            @PathVariable @Positive(message = "commentId 必须为正整数") long commentId,
            Authentication authentication) {
        long userId = Long.parseLong(authentication.getName());
        commentService.deleteComment(commentId, userId);
        return ApiResponse.ok(null);
    }

    private Long currentUserIdOrNull(Authentication authentication) {
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }
        try {
            return Long.parseLong(authentication.getName());
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
