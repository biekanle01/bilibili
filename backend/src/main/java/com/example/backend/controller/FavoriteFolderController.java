package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.FavoriteFolderRequest;
import com.example.backend.dto.FavoritePageQuery;
import com.example.backend.service.UserFavoriteFolderService;
import com.example.backend.vo.FavoriteFolderVO;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoListItemVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 收藏夹管理接口：全部基于当前登录用户身份，不接受客户端传入用户 ID。
 */
@RestController
@RequestMapping("/api/users/me/favorite-folders")
@Validated
@RequiredArgsConstructor
@Tag(name = "favorite-folder", description = "收藏夹分组")
public class FavoriteFolderController {

    private final UserFavoriteFolderService folderService;

    @GetMapping
    @Operation(operationId = "listFavoriteFolders", summary = "查询我的收藏夹列表")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<List<FavoriteFolderVO>> listFolders(Authentication authentication) {
        return ApiResponse.ok(folderService.listFolders(userId(authentication)));
    }

    @PostMapping
    @Operation(operationId = "createFavoriteFolder", summary = "创建收藏夹")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<FavoriteFolderVO> createFolder(
            @Valid @RequestBody FavoriteFolderRequest request,
            Authentication authentication) {
        return ApiResponse.ok(folderService.createFolder(userId(authentication), request.name()));
    }

    @GetMapping("/{folderId}")
    @Operation(operationId = "getFavoriteFolder", summary = "查询收藏夹详情")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<FavoriteFolderVO> getFolder(
            @PathVariable @Positive(message = "folderId 必须为正整数") long folderId,
            Authentication authentication) {
        return ApiResponse.ok(folderService.getFolder(userId(authentication), folderId));
    }

    @PatchMapping("/{folderId}")
    @Operation(operationId = "updateFavoriteFolder", summary = "重命名收藏夹")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<FavoriteFolderVO> renameFolder(
            @PathVariable @Positive(message = "folderId 必须为正整数") long folderId,
            @Valid @RequestBody FavoriteFolderRequest request,
            Authentication authentication) {
        return ApiResponse.ok(folderService.renameFolder(userId(authentication), folderId, request.name()));
    }

    @DeleteMapping("/{folderId}")
    @Operation(operationId = "deleteFavoriteFolder", summary = "删除收藏夹并迁移其中的收藏")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> deleteFolder(
            @PathVariable @Positive(message = "folderId 必须为正整数") long folderId,
            Authentication authentication) {
        folderService.deleteFolder(userId(authentication), folderId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/{folderId}/videos")
    @Operation(operationId = "listFavoriteFolderVideos", summary = "分页查询收藏夹内视频")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PageResult<VideoListItemVO>> listFolderVideos(
            @PathVariable @Positive(message = "folderId 必须为正整数") long folderId,
            @Valid @ParameterObject @ModelAttribute FavoritePageQuery query,
            Authentication authentication) {
        return ApiResponse.ok(folderService.pageFolderVideos(userId(authentication), folderId,
                query.getPage(), query.getSize()));
    }

    private long userId(Authentication authentication) {
        return Long.parseLong(authentication.getName());
    }
}
