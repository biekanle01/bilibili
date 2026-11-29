package com.example.backend.service.impl;

import com.example.backend.common.AvatarReviewStatus;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.SensitiveWordChecker;
import com.example.backend.entity.User;
import com.example.backend.entity.UserAvatarHistory;
import com.example.backend.mapper.UserAvatarHistoryMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.service.AvatarHistoryService;
import com.example.backend.service.AvatarReviewService;
import com.example.backend.storage.AvatarUrlResolver;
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

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AvatarUploadTest {

    private static final long MAX_AVATAR_SIZE = 5L * 1024 * 1024;
    private static final String OLD_AVATAR = "http://localhost:9000/bilibili-media/avatars/1/old.png";

    private UserMapper userMapper;
    private StorageService storageService;
    private AvatarReviewService avatarReviewService;
    private UserAvatarHistoryMapper avatarHistoryMapper;
    private ProfileServiceImpl profileService;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        storageService = mock(StorageService.class);
        avatarReviewService = mock(AvatarReviewService.class);
        avatarHistoryMapper = mock(UserAvatarHistoryMapper.class);
        AvatarUrlResolver avatarUrlResolver = mock(AvatarUrlResolver.class);
        when(avatarUrlResolver.resolve(anyString()))
                .thenAnswer(invocation -> "http://localhost:9000/bilibili-media/" + invocation.getArgument(0));
        when(avatarReviewService.review(anyString(), anyLong(), any()))
                .thenReturn(AvatarReviewService.ReviewOutcome.pending("等待人工审核"));
        profileService = new ProfileServiceImpl(userMapper, new SensitiveWordChecker(), storageService,
                avatarUrlResolver, avatarReviewService, mock(AvatarHistoryService.class),
                avatarHistoryMapper, MAX_AVATAR_SIZE);
    }

    @ParameterizedTest
    @MethodSource("supportedImages")
    void pendingReview_shouldKeepCurrentAvatarAndRecordHistory(byte[] content, String contentType, String extension) {
        User user = user(1L, OLD_AVATAR, 2);
        when(userMapper.selectById(1L)).thenReturn(user);
        stubUpload();

        AvatarUploadVO result = profileService.uploadAvatar(1L,
                multipart("avatar." + extension, contentType, content), 2);

        assertThat(result.reviewStatus()).isEqualTo("PENDING");
        assertThat(result.avatarUrl()).isEqualTo(OLD_AVATAR);
        assertThat(result.pendingAvatarUrl())
                .startsWith("http://localhost:9000/bilibili-media/avatars/1/")
                .endsWith("." + extension);
        assertThat(result.version()).isEqualTo(2);
        ArgumentCaptor<String> objectKey = ArgumentCaptor.forClass(String.class);
        verify(storageService).upload(any(Path.class), objectKey.capture(), eq(contentType), eq(false));
        assertThat(objectKey.getValue()).startsWith("avatars/1/").endsWith("." + extension);
        verify(avatarHistoryMapper).insert(any(UserAvatarHistory.class));
        verify(userMapper, never()).updateAvatar(anyLong(), anyString(), anyInt());
    }

    @Test
    void approvedReview_shouldBecomeCurrentAvatar() {
        User user = user(1L, OLD_AVATAR, 2);
        User latest = user(1L, "http://localhost:9000/bilibili-media/avatars/1/new.png", 3);
        when(userMapper.selectById(1L)).thenReturn(user, latest);
        when(avatarReviewService.review(anyString(), anyLong(), any()))
                .thenReturn(AvatarReviewService.ReviewOutcome.approved("ok"));
        when(userMapper.updateAvatar(anyLong(), anyString(), anyInt())).thenReturn(1);
        stubUpload();

        AvatarUploadVO result = profileService.uploadAvatar(1L,
                multipart("avatar.png", "image/png", png()), 2);

        assertThat(result.reviewStatus()).isEqualTo("APPROVED");
        assertThat(result.pendingAvatarUrl()).isNull();
        assertThat(result.version()).isEqualTo(3);
        verify(userMapper).updateAvatar(eq(1L), anyString(), eq(2));
        verify(avatarHistoryMapper).markCurrent(anyLong(), eq(1L));
    }

    @Test
    void rejectedReview_shouldNotChangeCurrentAvatar() {
        when(userMapper.selectById(1L)).thenReturn(user(1L, OLD_AVATAR, 2));
        when(avatarReviewService.review(anyString(), anyLong(), any()))
                .thenReturn(AvatarReviewService.ReviewOutcome.rejected("违规"));
        stubUpload();

        AvatarUploadVO result = profileService.uploadAvatar(1L,
                multipart("avatar.png", "image/png", png()), 2);

        assertThat(result.reviewStatus()).isEqualTo("REJECTED");
        assertThat(result.avatarUrl()).isEqualTo(OLD_AVATAR);
        verify(userMapper, never()).updateAvatar(anyLong(), anyString(), anyInt());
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
    void shouldRejectMissingAvatarVersion() {
        BusinessException exception = exceptionOf(() -> profileService.uploadAvatar(1L,
                multipart("avatar.png", "image/png", png()), null));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    private void stubUpload() {
        when(storageService.upload(any(Path.class), anyString(), anyString(), anyBoolean()))
                .thenAnswer(invocation -> {
                    String objectKey = invocation.getArgument(1);
                    String contentType = invocation.getArgument(2);
                    return new StoredObject(objectKey,
                            "http://localhost:9000/bilibili-media/" + objectKey, 100, contentType);
                });
        when(avatarHistoryMapper.insert(any(UserAvatarHistory.class))).thenAnswer(invocation -> {
            UserAvatarHistory history = invocation.getArgument(0);
            history.setId(10L);
            history.setCreatedAt(LocalDateTime.now());
            return 1;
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
        return render("jpg", BufferedImage.TYPE_INT_RGB);
    }

    private static byte[] png() {
        return render("png", BufferedImage.TYPE_INT_ARGB);
    }

    private static byte[] render(String format, int imageType) {
        try {
            BufferedImage image = new BufferedImage(200, 200, imageType);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ImageIO.write(image, format, output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static byte[] webp() {
        return new byte[]{'R', 'I', 'F', 'F', 0x24, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P'};
    }
}
