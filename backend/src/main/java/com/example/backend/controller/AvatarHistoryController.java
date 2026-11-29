package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.RestoreAvatarRequest;
import com.example.backend.service.AvatarHistoryService;
import com.example.backend.vo.AvatarHistoryVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 当前用户头像历史：查询、恢复、删除。
 */
@RestController
@RequestMapping("/api/users/me/avatar-history")
@RequiredArgsConstructor
@Tag(name = "avatar", description = "头像历史管理")
public class AvatarHistoryController {

    private final AvatarHistoryService avatarHistoryService;

    @GetMapping
    @Operation(operationId = "listMyAvatarHistory", summary = "查询当前用户头像历史")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<List<AvatarHistoryVO>> list(Authentication authentication) {
        return ApiResponse.ok(avatarHistoryService.list(userId(authentication)));
    }

    @PostMapping("/{historyId}/restore")
    @Operation(operationId = "restoreAvatar", summary = "将历史头像恢复为当前头像")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<AvatarHistoryVO> restore(@PathVariable("historyId") long historyId,
                                                @Valid @RequestBody RestoreAvatarRequest request,
                                                Authentication authentication) {
        return ApiResponse.ok(avatarHistoryService.restore(
                userId(authentication), historyId, request.version()));
    }

    @DeleteMapping("/{historyId}")
    @Operation(operationId = "deleteAvatarHistory", summary = "删除指定历史头像")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> delete(@PathVariable("historyId") long historyId,
                                    Authentication authentication) {
        avatarHistoryService.delete(userId(authentication), historyId);
        return ApiResponse.ok(null);
    }

    private long userId(Authentication authentication) {
        return Long.parseLong(authentication.getName());
    }
}
