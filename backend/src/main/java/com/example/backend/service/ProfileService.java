package com.example.backend.service;

import com.example.backend.dto.UpdateProfileRequest;
import com.example.backend.vo.AvatarUploadVO;
import com.example.backend.vo.NicknameAvailabilityVO;
import com.example.backend.vo.UserProfileVO;
import org.springframework.web.multipart.MultipartFile;

/**
 * 个人资料：查询、昵称修改、昵称可用性检测与头像上传。
 */
public interface ProfileService {

    UserProfileVO getProfile(long userId);

    UserProfileVO updateNickname(long userId, UpdateProfileRequest request);

    NicknameAvailabilityVO checkNicknameAvailability(long userId, String nickname);

    AvatarUploadVO uploadAvatar(long userId, MultipartFile file, Integer version);
}
