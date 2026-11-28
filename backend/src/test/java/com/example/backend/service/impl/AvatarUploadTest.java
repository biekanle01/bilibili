package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.SensitiveWordChecker;
import com.example.backend.entity.User;
import com.example.backend.mapper.UserMapper;
import com.example.backend.storage.StorageService;
import com.example.backend.storage.StoredObject;
import com.example.backend.vo.AvatarUploadVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AvatarUploadTest {

    private static final long MAX_AVATAR_SIZE = 5L * 1024 * 1024;

    private UserMapper userMapper;
    private StorageService storageService;
    private ProfileServiceImpl profileService;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        storageService = mock(StorageService.class);
        profileService = new ProfileServiceImpl(userMapper, new SensitiveWordChecker(), storageService,
                ProfileServiceImplTest.minioProperties(), MAX_AVATAR_SIZE);
    }

    @ParameterizedTest
    @MethodSource("supportedImages")
    void shouldUploadSupportedImageTypes(byte[] content, String contentType, String extension) {
        stubSuccessfulUpload();

        AvatarUploadVO result = profileService.uploadAvatar(1L, multipart("avatar." + extension, contentType, content), 2);

        assertThat(result.avatarUrl())
                .startsWith("http://localhost:9000/bilibili-media/avatars/1/")
                .endsWith("." + extension);
        assertThat(result.version()).isEqualTo(3);
        assertThat(result.updatedAt()).isEqualTo(java.time.LocalDateTime.of(2026, 11, 29, 10, 0));
        ArgumentCaptor<String> objectKey = ArgumentCaptor.forClass(String.class);
        verify(storageService).upload(any(Path.class), objectKey.capture(), eq(contentType), eq(false));
        assertThat(objectKey.getValue()).startsWith("avatars/1/").endsWith("." + extension);
    }

    @Test
    void shouldRejectFakeImageType() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, null, 2));

        BusinessException exception = exceptionOf(() -> profileService.uploadAvatar(1L,
                multipart("avatar.png", "image/png", "not-an-image".getBytes()), 2));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.AVATAR_TYPE_UNSUPPORTED);
        verify(storageService, never()).upload(any(), anyString(), anyString(), anyBoolean());
    }

    @Test
    void shouldRejectEmptyFile() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, null, 2));

        BusinessException exception = exceptionOf(() -> profileService.uploadAvatar(1L,
                multipart("avatar.png", "image/png", new byte[0]), 2));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(storageService, never()).upload(any(), anyString(), anyString(), anyBoolean());
    }

    @Test
    void shouldRejectFileLargerThanFiveMegabytes() {
        byte[] oversized = new byte[(int) MAX_AVATAR_SIZE + 1];
        oversized[0] = (byte) 0xFF;
        oversized[1] = (byte) 0xD8;
        oversized[2] = (byte) 0xFF;
        when(userMapper.selectById(1L)).thenReturn(user(1L, null, 2));

        BusinessException exception = exceptionOf(() -> profileService.uploadAvatar(1L,
                multipart("avatar.jpg", "image/jpeg", oversized), 2));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.AVATAR_TOO_LARGE);
        verify(storageService, never()).upload(any(), anyString(), anyString(), anyBoolean());
    }

    @Test
    void shouldRejectStaleVersionBeforeCreatingObject() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, null, 2));

        BusinessException exception = exceptionOf(() -> profileService.uploadAvatar(1L,
                multipart("avatar.png", "image/png", png()), 1));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.PROFILE_VERSION_CONFLICT);
        verify(storageService, never()).upload(any(), anyString(), anyString(), anyBoolean());
    }

    @Test
    void shouldReturnInternalErrorWhenStorageFails() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, null, 2));
        when(storageService.upload(any(Path.class), anyString(), anyString(), anyBoolean()))
                .thenThrow(new BusinessException(ErrorCode.INTERNAL_ERROR, "对象存储操作失败，请稍后重试"));

        BusinessException exception = exceptionOf(() -> profileService.uploadAvatar(1L,
                multipart("avatar.png", "image/png", png()), 2));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INTERNAL_ERROR);
        verify(userMapper, never()).updateAvatar(anyLong(), anyString(), anyInt());
    }

    @Test
    void shouldDeleteNewObjectWhenConditionalUpdateFails() {
        stubUploadResponse();
        when(userMapper.selectById(1L)).thenReturn(user(1L, null, 2));
        when(userMapper.updateAvatar(anyLong(), anyString(), anyInt())).thenReturn(0);

        BusinessException exception = exceptionOf(() -> profileService.uploadAvatar(1L,
                multipart("avatar.png", "image/png", png()), 2));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.PROFILE_VERSION_CONFLICT);
        ArgumentCaptor<String> objectKey = ArgumentCaptor.forClass(String.class);
        verify(storageService).upload(any(Path.class), objectKey.capture(), eq("image/png"), eq(false));
        verify(storageService).delete(objectKey.getValue());
    }

    @Test
    void shouldDeleteOldAvatarAfterSuccessfulUpdate() {
        User user = user(1L, "http://localhost:9000/bilibili-media/avatars/1/old.png", 2);
        User latest = user(1L, "http://localhost:9000/bilibili-media/avatars/1/new.png", 3);
        when(userMapper.selectById(1L)).thenReturn(user, latest);
        stubUploadResponse();
        when(userMapper.updateAvatar(anyLong(), anyString(), anyInt())).thenReturn(1);

        AvatarUploadVO result = profileService.uploadAvatar(1L,
                multipart("avatar.png", "image/png", png()), 2);

        assertThat(result.version()).isEqualTo(3);
        verify(storageService).delete("avatars/1/old.png");
    }

    @Test
    void shouldIgnoreOldAvatarDeletionFailure() {
        User user = user(1L, "http://localhost:9000/bilibili-media/avatars/1/old.png", 2);
        User latest = user(1L, "http://localhost:9000/bilibili-media/avatars/1/new.png", 3);
        when(userMapper.selectById(1L)).thenReturn(user, latest);
        stubUploadResponse();
        when(userMapper.updateAvatar(anyLong(), anyString(), anyInt())).thenReturn(1);
        doThrow(new BusinessException(ErrorCode.INTERNAL_ERROR, "对象存储操作失败"))
                .when(storageService).delete("avatars/1/old.png");

        AvatarUploadVO result = profileService.uploadAvatar(1L,
                multipart("avatar.png", "image/png", png()), 2);

        assertThat(result.version()).isEqualTo(3);
        assertThat(result.avatarUrl()).startsWith("http://localhost:9000/bilibili-media/avatars/1/");
    }

    @Test
    void shouldRejectMissingAvatarVersion() {
        BusinessException exception = exceptionOf(() -> profileService.uploadAvatar(1L,
                multipart("avatar.png", "image/png", png()), null));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    private void stubSuccessfulUpload() {
        User user = user(1L, null, 2);
        User latest = user(1L, "http://localhost:9000/bilibili-media/avatars/1/new.png", 3);
        when(userMapper.selectById(1L)).thenReturn(user, latest);
        stubUploadResponse();
        when(userMapper.updateAvatar(anyLong(), anyString(), anyInt())).thenReturn(1);
    }

    private void stubUploadResponse() {
        when(storageService.upload(any(Path.class), anyString(), anyString(), anyBoolean()))
                .thenAnswer(invocation -> {
                    String objectKey = invocation.getArgument(1);
                    String contentType = invocation.getArgument(2);
                    return new StoredObject(objectKey,
                            "http://localhost:9000/bilibili-media/" + objectKey, 100, contentType);
                });
    }

    private MultipartFile multipart(String filename, String contentType, byte[] content) {
        return new MockMultipartFile("file", filename, contentType, content);
    }

    private User user(long id, String avatarUrl, int version) {
        return ProfileServiceImplTest.sampleUser(id, "爱丽丝", avatarUrl, version);
    }

    private BusinessException exceptionOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException exception) {
            return exception;
        }
        throw new AssertionError("预期抛出 BusinessException");
    }

    private static Stream<Arguments> supportedImages() {
        return Stream.of(
                Arguments.of(jpeg(), "image/jpeg", "jpg"),
                Arguments.of(png(), "image/png", "png"),
                Arguments.of(webp(), "image/webp", "webp"));
    }

    private static byte[] jpeg() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0,
                0x00, 0x10, 'J', 'F', 'I', 'F', 0x00, 0x01};
    }

    private static byte[] png() {
        return new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x0D};
    }

    private static byte[] webp() {
        return new byte[]{'R', 'I', 'F', 'F', 0x24, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P'};
    }
}
