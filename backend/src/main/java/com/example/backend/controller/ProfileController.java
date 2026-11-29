package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.dto.UpdateProfileRequest;
import com.example.backend.service.ProfileService;
import com.example.backend.vo.AvatarUploadVO;
import com.example.backend.vo.NicknameAvailabilityVO;
import com.example.backend.vo.UserProfileVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 个人资料接口：查询、昵称修改、昵称可用性检测、头像上传。
 */
@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
@Tag(name = "profile", description = "个人资料")
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping("/profile")
    @Operation(operationId = "getUserProfile", summary = "获取当前用户个人资料")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<UserProfileVO> getProfile(Authentication authentication) {
        return ApiResponse.ok(profileService.getProfile(userId(authentication)));
    }

    @PatchMapping("/profile")
    @Operation(operationId = "updateUserProfile", summary = "修改当前用户资料（昵称与个人简介）")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<UserProfileVO> updateProfile(
            @Valid @RequestBody UpdateProfileRequest request,
            Authentication authentication) {
        return ApiResponse.ok(profileService.updateProfile(userId(authentication), request));
    }

    @GetMapping("/nickname-availability")
    @Operation(operationId = "checkNicknameAvailability", summary = "检测昵称是否可用")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<NicknameAvailabilityVO> checkNicknameAvailability(
            @RequestParam(value = "nickname", required = false) String nickname,
            Authentication authentication) {
        return ApiResponse.ok(profileService.checkNicknameAvailability(userId(authentication), nickname));
    }

    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(operationId = "uploadAvatar", summary = "上传当前用户头像")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<AvatarUploadVO> uploadAvatar(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "version", required = false) Integer version,
            Authentication authentication) {
        return ApiResponse.ok(profileService.uploadAvatar(userId(authentication), file, version));
    }

    private long userId(Authentication authentication) {
        return Long.parseLong(authentication.getName());
    }
}
