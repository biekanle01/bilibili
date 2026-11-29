package com.example.backend.controller;

import com.example.backend.common.ApiResponse;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.dto.UpdateProfileRequest;
import com.example.backend.service.ProfileService;
import com.example.backend.vo.NicknameAvailabilityVO;
import com.example.backend.vo.UserProfileVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProfileControllerTest {

    private final ProfileService profileService = mock(ProfileService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ProfileController(profileService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getProfile_shouldReturnWhitelistFieldsOnly() throws Exception {
        when(profileService.getProfile(1L)).thenReturn(profile());

        mockMvc.perform(get("/api/users/me/profile").principal(principal()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value("1"))
                .andExpect(jsonPath("$.data.username").value("alice_01"))
                .andExpect(jsonPath("$.data.nickname").value("爱丽丝"))
                .andExpect(jsonPath("$.data.avatarUrl").value("http://localhost:9000/bilibili-media/avatars/1/a.png"))
                .andExpect(jsonPath("$.data.bio").value("热爱生活的 UP 主"))
                .andExpect(jsonPath("$.data.version").value(3))
                .andExpect(jsonPath("$.data.editableFields[0]").value("nickname"))
                .andExpect(jsonPath("$.data.editableFields[1]").value("avatarUrl"))
                .andExpect(jsonPath("$.data.editableFields[2]").value("bio"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.nicknameNormalized").doesNotExist())
                .andExpect(jsonPath("$.data.isDeleted").doesNotExist());
    }

    @Test
    void updateProfile_shouldPassNicknameAndVersion() throws Exception {
        when(profileService.updateProfile(eq(1L), any(UpdateProfileRequest.class))).thenReturn(profile());

        mockMvc.perform(patch("/api/users/me/profile")
                        .principal(principal())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"新的昵称\",\"version\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("爱丽丝"));

        verify(profileService).updateProfile(1L, new UpdateProfileRequest("新的昵称", 3, null));
    }

    @Test
    void updateProfile_shouldPassBio() throws Exception {
        when(profileService.updateProfile(eq(1L), any(UpdateProfileRequest.class))).thenReturn(profile());

        mockMvc.perform(patch("/api/users/me/profile")
                        .principal(principal())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"爱丽丝\",\"version\":3,\"bio\":\"新的简介\"}"))
                .andExpect(status().isOk());

        verify(profileService).updateProfile(1L, new UpdateProfileRequest("爱丽丝", 3, "新的简介"));
    }

    @Test
    void updateProfile_shouldRejectBlankNickname() throws Exception {
        mockMvc.perform(patch("/api/users/me/profile")
                        .principal(principal())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"\",\"version\":3}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void nicknameAvailability_shouldReturnReason() throws Exception {
        when(profileService.checkNicknameAvailability(1L, "鲍勃"))
                .thenReturn(new NicknameAvailabilityVO(false, "TAKEN"));

        mockMvc.perform(get("/api/users/me/nickname-availability")
                        .param("nickname", "鲍勃")
                        .principal(principal()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(false))
                .andExpect(jsonPath("$.data.reason").value("TAKEN"));
    }

    @Test
    void nicknameAvailability_shouldReturnBadRequestWhenMissingParameter() throws Exception {
        when(profileService.checkNicknameAvailability(1L, null))
                .thenThrow(new BusinessException(ErrorCode.BAD_REQUEST, "nickname: 昵称不能为空"));

        mockMvc.perform(get("/api/users/me/nickname-availability").principal(principal()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40001));
    }

    @Test
    void maxUploadSizeExceeded_shouldMapTo41301() {
        ResponseEntity<ApiResponse<Void>> response = new GlobalExceptionHandler()
                .handleMaxUploadSizeExceeded(new MaxUploadSizeExceededException(6L * 1024 * 1024));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(ErrorCode.AVATAR_TOO_LARGE.getCode());
    }

    private UserProfileVO profile() {
        return new UserProfileVO("1", "alice_01", "爱丽丝",
                "http://localhost:9000/bilibili-media/avatars/1/a.png",
                "热爱生活的 UP 主",
                LocalDateTime.of(2026, 11, 28, 22, 0),
                LocalDateTime.of(2026, 11, 29, 10, 0),
                3, List.of("nickname", "avatarUrl", "bio"));
    }

    private UsernamePasswordAuthenticationToken principal() {
        return new UsernamePasswordAuthenticationToken("1", null);
    }
}
