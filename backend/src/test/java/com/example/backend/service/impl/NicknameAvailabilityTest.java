package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.SensitiveWordChecker;
import com.example.backend.mapper.UserAvatarHistoryMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.service.AvatarHistoryService;
import com.example.backend.service.AvatarReviewService;
import com.example.backend.storage.AvatarUrlResolver;
import com.example.backend.storage.StorageService;
import com.example.backend.vo.NicknameAvailabilityVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NicknameAvailabilityTest {

    private UserMapper userMapper;
    private ProfileServiceImpl profileService;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        profileService = new ProfileServiceImpl(userMapper, new SensitiveWordChecker(),
                mock(StorageService.class), mock(AvatarUrlResolver.class), mock(AvatarReviewService.class),
                mock(AvatarHistoryService.class), mock(UserAvatarHistoryMapper.class), 5L * 1024 * 1024);
    }

    @Test
    void shouldReportAvailableWhenNicknameIsFree() {
        when(userMapper.selectCount(any())).thenReturn(0L);

        NicknameAvailabilityVO result = profileService.checkNicknameAvailability(1L, "新的昵称");

        assertThat(result.available()).isTrue();
        assertThat(result.reason()).isNull();
    }

    @Test
    void shouldReportTakenWhenNicknameExists() {
        when(userMapper.selectCount(any())).thenReturn(1L);

        NicknameAvailabilityVO result = profileService.checkNicknameAvailability(1L, "鲍勃");

        assertThat(result.available()).isFalse();
        assertThat(result.reason()).isEqualTo("TAKEN");
    }

    @Test
    void shouldReportSensitiveForWhitespaceVariant() {
        NicknameAvailabilityVO result = profileService.checkNicknameAvailability(1L, " Bad Word ");

        assertThat(result.available()).isFalse();
        assertThat(result.reason()).isEqualTo("SENSITIVE");
    }

    @Test
    void shouldReportInvalidFormatForTooShortNickname() {
        NicknameAvailabilityVO result = profileService.checkNicknameAvailability(1L, "a");

        assertThat(result.available()).isFalse();
        assertThat(result.reason()).isEqualTo("INVALID_FORMAT");
    }

    @Test
    void shouldRejectMissingNickname() {
        BusinessException exception = exceptionOf(() ->
                profileService.checkNicknameAvailability(1L, null));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void shouldRejectBlankNickname() {
        BusinessException exception = exceptionOf(() ->
                profileService.checkNicknameAvailability(1L, "   "));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void shouldRejectNicknameLongerThan16CodePoints() {
        BusinessException exception = exceptionOf(() ->
                profileService.checkNicknameAvailability(1L, "abcdefghijklmnopq"));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void shouldAcceptSixteenCodePoints() {
        when(userMapper.selectCount(any())).thenReturn(0L);

        NicknameAvailabilityVO result = profileService.checkNicknameAvailability(1L, "abcdefghijklmnop");

        assertThat(result.available()).isTrue();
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
