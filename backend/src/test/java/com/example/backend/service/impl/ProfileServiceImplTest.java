package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.ProfileValidation;
import com.example.backend.common.SensitiveWordChecker;
import com.example.backend.config.MinioProperties;
import com.example.backend.dto.UpdateProfileRequest;
import com.example.backend.entity.User;
import com.example.backend.mapper.UserAvatarHistoryMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.service.AvatarHistoryService;
import com.example.backend.service.AvatarReviewService;
import com.example.backend.storage.AvatarUrlResolver;
import com.example.backend.storage.StorageService;
import com.example.backend.vo.UserProfileVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProfileServiceImplTest {

    private static final long MAX_AVATAR_SIZE = 5L * 1024 * 1024;

    private UserMapper userMapper;
    private StorageService storageService;
    private ProfileServiceImpl profileService;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        storageService = mock(StorageService.class);
        profileService = new ProfileServiceImpl(userMapper, new SensitiveWordChecker(), storageService,
                mock(AvatarUrlResolver.class), mock(AvatarReviewService.class),
                mock(AvatarHistoryService.class), mock(UserAvatarHistoryMapper.class), MAX_AVATAR_SIZE);
    }

    @Test
    void getProfile_shouldReturnWhitelistFieldsAndEditableFields() {
        when(userMapper.selectById(1L)).thenReturn(sampleUser(1L, "爱丽丝", null, 3));

        UserProfileVO profile = profileService.getProfile(1L);

        assertThat(profile.id()).isEqualTo("1");
        assertThat(profile.username()).isEqualTo("alice_01");
        assertThat(profile.nickname()).isEqualTo("爱丽丝");
        assertThat(profile.avatarUrl()).isNull();
        assertThat(profile.bio()).isNull();
        assertThat(profile.version()).isEqualTo(3);
        assertThat(profile.editableFields()).containsExactly("nickname", "avatarUrl", "bio");
        assertThat(profile.createdAt()).isEqualTo(LocalDateTime.of(2026, 11, 28, 22, 0));
    }

    @Test
    void getProfile_shouldRejectMissingUser() {
        when(userMapper.selectById(9L)).thenReturn(null);

        BusinessException exception = exceptionOf(() -> profileService.getProfile(9L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    void updateNickname_shouldAcceptTwoCodePoints() {
        assertNicknameUpdated("ab");
    }

    @Test
    void updateNickname_shouldAcceptSixteenCodePoints() {
        assertNicknameUpdated("abcdefghijklmnop");
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "abcdefghijklmnopq", "   ", "bad\nname"})
    void updateNickname_shouldRejectInvalidFormat(String nickname) {
        when(userMapper.selectById(1L)).thenReturn(sampleUser(1L, "爱丽丝", null, 0));

        BusinessException exception = exceptionOf(() ->
                profileService.updateProfile(1L, new UpdateProfileRequest(nickname, 0, null)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(userMapper, never()).updateProfile(anyLong(), anyString(), anyString(), any(), anyInt());
    }

    @Test
    void updateNickname_shouldTrimDisplayValueAndIncrementVersion() {
        User user = sampleUser(1L, "爱丽丝", null, 2);
        User updated = sampleUser(1L, "新的昵称", null, 3);
        when(userMapper.selectById(1L)).thenReturn(user, updated);
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.updateProfile(anyLong(), anyString(), anyString(), any(), anyInt())).thenReturn(1);

        UserProfileVO profile = profileService.updateProfile(1L,
                new UpdateProfileRequest("  新的昵称  ", 2, null));

        assertThat(profile.nickname()).isEqualTo("新的昵称");
        assertThat(profile.version()).isEqualTo(3);
        verify(userMapper).updateProfile(anyLong(), anyString(), anyString(), any(), anyInt());
    }

    @Test
    void updateNickname_shouldRejectSensitiveWord() {
        when(userMapper.selectById(1L)).thenReturn(sampleUser(1L, "爱丽丝", null, 0));

        BusinessException exception = exceptionOf(() ->
                profileService.updateProfile(1L, new UpdateProfileRequest("BadWord", 0, null)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NICKNAME_SENSITIVE);
        verify(userMapper, never()).updateProfile(anyLong(), anyString(), anyString(), any(), anyInt());
    }

    @Test
    void updateNickname_shouldRejectTakenNickname() {
        when(userMapper.selectById(1L)).thenReturn(sampleUser(1L, "爱丽丝", null, 0));
        when(userMapper.selectCount(any())).thenReturn(1L);

        BusinessException exception = exceptionOf(() ->
                profileService.updateProfile(1L, new UpdateProfileRequest("鲍勃", 0, null)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NICKNAME_TAKEN);
        verify(userMapper, never()).updateProfile(anyLong(), anyString(), anyString(), any(), anyInt());
    }

    @Test
    void updateNickname_shouldConvertDuplicateKeyToConflict() {
        when(userMapper.selectById(1L)).thenReturn(sampleUser(1L, "爱丽丝", null, 0));
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.updateProfile(anyLong(), anyString(), anyString(), any(), anyInt()))
                .thenThrow(new DuplicateKeyException("uk_user_nickname_normalized"));

        BusinessException exception = exceptionOf(() ->
                profileService.updateProfile(1L, new UpdateProfileRequest("鲍勃", 0, null)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NICKNAME_TAKEN);
    }

    @Test
    void updateNickname_shouldShortCircuitWhenNormalizedNicknameUnchanged() {
        when(userMapper.selectById(1L)).thenReturn(sampleUser(1L, "Alice", null, 5));

        UserProfileVO profile = profileService.updateProfile(1L,
                new UpdateProfileRequest("alice", 5, null));

        assertThat(profile.nickname()).isEqualTo("Alice");
        assertThat(profile.version()).isEqualTo(5);
        verify(userMapper, never()).updateProfile(anyLong(), anyString(), anyString(), any(), anyInt());
    }

    @Test
    void updateNickname_shouldRejectStaleVersion() {
        when(userMapper.selectById(1L)).thenReturn(sampleUser(1L, "爱丽丝", null, 5));

        BusinessException exception = exceptionOf(() ->
                profileService.updateProfile(1L, new UpdateProfileRequest("鲍勃", 4, null)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.PROFILE_VERSION_CONFLICT);
        verify(userMapper, never()).updateProfile(anyLong(), anyString(), anyString(), any(), anyInt());
    }

    @Test
    void updateNickname_shouldRejectWhenConditionalUpdateAffectsNoRow() {
        when(userMapper.selectById(1L)).thenReturn(sampleUser(1L, "爱丽丝", null, 5));
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.updateProfile(anyLong(), anyString(), anyString(), any(), anyInt())).thenReturn(0);

        BusinessException exception = exceptionOf(() ->
                profileService.updateProfile(1L, new UpdateProfileRequest("鲍勃", 5, null)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.PROFILE_VERSION_CONFLICT);
    }

    @Test
    void updateNickname_shouldRejectMissingUser() {
        when(userMapper.selectById(1L)).thenReturn(null);

        BusinessException exception = exceptionOf(() ->
                profileService.updateProfile(1L, new UpdateProfileRequest("鲍勃", 0, null)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    void updateBio_shouldTrimAndIncrementVersion() {
        User user = sampleUser(1L, "爱丽丝", null, 0);
        User updated = sampleUser(1L, "爱丽丝", null, 1);
        updated.setBio("你好，我是爱丽丝");
        when(userMapper.selectById(1L)).thenReturn(user, updated);
        when(userMapper.updateProfile(anyLong(), anyString(), anyString(), any(), anyInt())).thenReturn(1);

        UserProfileVO profile = profileService.updateProfile(1L,
                new UpdateProfileRequest("爱丽丝", 0, "  你好，我是爱丽丝  "));

        assertThat(profile.bio()).isEqualTo("你好，我是爱丽丝");
        assertThat(profile.version()).isEqualTo(1);
        verify(userMapper, never()).selectCount(any());
        verify(userMapper).updateProfile(1L, "爱丽丝", "爱丽丝", "你好，我是爱丽丝", 0);
    }

    @Test
    void updateBio_shouldClearWhenBlank() {
        User user = sampleUser(1L, "爱丽丝", null, 2);
        user.setBio("旧简介");
        User updated = sampleUser(1L, "爱丽丝", null, 3);
        when(userMapper.selectById(1L)).thenReturn(user, updated);
        when(userMapper.updateProfile(anyLong(), anyString(), anyString(), any(), anyInt())).thenReturn(1);

        UserProfileVO profile = profileService.updateProfile(1L,
                new UpdateProfileRequest("爱丽丝", 2, "   "));

        assertThat(profile.bio()).isNull();
        verify(userMapper).updateProfile(1L, "爱丽丝", "爱丽丝", null, 2);
    }

    @Test
    void updateBio_shouldAcceptTwoHundredCodePoints() {
        String bio = "😀".repeat(200);
        User user = sampleUser(1L, "爱丽丝", null, 0);
        User updated = sampleUser(1L, "爱丽丝", null, 1);
        updated.setBio(bio);
        when(userMapper.selectById(1L)).thenReturn(user, updated);
        when(userMapper.updateProfile(anyLong(), anyString(), anyString(), any(), anyInt())).thenReturn(1);

        UserProfileVO profile = profileService.updateProfile(1L,
                new UpdateProfileRequest("爱丽丝", 0, bio));

        assertThat(profile.bio()).isEqualTo(bio);
    }

    @Test
    void updateBio_shouldRejectTooLong() {
        when(userMapper.selectById(1L)).thenReturn(sampleUser(1L, "爱丽丝", null, 0));

        BusinessException exception = exceptionOf(() ->
                profileService.updateProfile(1L, new UpdateProfileRequest("爱丽丝", 0, "a".repeat(201))));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(userMapper, never()).updateProfile(anyLong(), anyString(), anyString(), any(), anyInt());
    }

    @Test
    void updateBio_shouldTreatNullAsUnchangedWhenNicknameChanges() {
        User user = sampleUser(1L, "爱丽丝", null, 0);
        user.setBio("保留的简介");
        User updated = sampleUser(1L, "鲍勃", null, 1);
        updated.setBio("保留的简介");
        when(userMapper.selectById(1L)).thenReturn(user, updated);
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.updateProfile(anyLong(), anyString(), anyString(), any(), anyInt())).thenReturn(1);

        UserProfileVO profile = profileService.updateProfile(1L,
                new UpdateProfileRequest("鲍勃", 0, null));

        assertThat(profile.bio()).isEqualTo("保留的简介");
        verify(userMapper).updateProfile(1L, "鲍勃", "鲍勃", "保留的简介", 0);
    }

    @Test
    void updateProfile_shouldShortCircuitWhenNothingChanged() {
        User user = sampleUser(1L, "爱丽丝", null, 5);
        user.setBio("简介");
        when(userMapper.selectById(1L)).thenReturn(user);

        UserProfileVO profile = profileService.updateProfile(1L,
                new UpdateProfileRequest("爱丽丝", 5, " 简介 "));

        assertThat(profile.version()).isEqualTo(5);
        verify(userMapper, never()).updateProfile(anyLong(), anyString(), anyString(), any(), anyInt());
    }

    private void assertNicknameUpdated(String nickname) {
        User user = sampleUser(1L, "爱丽丝", null, 0);
        User updated = sampleUser(1L, nickname, null, 1);
        when(userMapper.selectById(1L)).thenReturn(user, updated);
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(userMapper.updateProfile(anyLong(), anyString(), anyString(), any(), anyInt())).thenReturn(1);

        UserProfileVO profile = profileService.updateProfile(1L,
                new UpdateProfileRequest(nickname, 0, null));

        assertThat(profile.nickname()).isEqualTo(nickname);
        assertThat(profile.version()).isEqualTo(1);
    }

    static User sampleUser(long id, String nickname, String avatarUrl, Integer version) {
        User user = new User();
        user.setId(id);
        user.setUsername("alice_01");
        user.setUsernameNormalized("alice_01");
        user.setNickname(nickname);
        user.setNicknameNormalized(ProfileValidation.normalize(nickname));
        user.setAvatarUrl(avatarUrl);
        user.setVersion(version);
        user.setIsDeleted(0);
        user.setCreatedAt(LocalDateTime.of(2026, 11, 28, 22, 0));
        user.setUpdatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
        return user;
    }

    static MinioProperties minioProperties() {
        MinioProperties properties = new MinioProperties();
        properties.setEndpoint("http://localhost:9000");
        properties.setAccessKey("bilibili");
        properties.setSecretKey("bilibili123456");
        properties.setBucket("bilibili-media");
        properties.setPublicBaseUrl("http://localhost:9000");
        return properties;
    }

    private BusinessException exceptionOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException exception) {
            return exception;
        }
        throw new AssertionError("预期抛出 BusinessException");
    }
}
