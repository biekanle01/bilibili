package com.example.backend.controller;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.GlobalExceptionHandler;
import com.example.backend.service.UserFavoriteFolderService;
import com.example.backend.vo.FavoriteFolderVO;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoListItemVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FavoriteFolderControllerTest {

    private final UserFavoriteFolderService folderService = mock(UserFavoriteFolderService.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new FavoriteFolderController(folderService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listFolders_shouldUseAuthenticatedUserId() throws Exception {
        when(folderService.listFolders(7L)).thenReturn(List.of(folder("5", true)));

        mockMvc.perform(get("/api/users/me/favorite-folders").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].id").value("5"))
                .andExpect(jsonPath("$.data[0].isDefault").value(true));

        verify(folderService).listFolders(7L);
    }

    @Test
    void createFolder_shouldPassName() throws Exception {
        when(folderService.createFolder(7L, "学习")).thenReturn(folder("9", false));

        mockMvc.perform(post("/api/users/me/favorite-folders")
                        .principal(authenticated("7"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"学习\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value("9"));

        verify(folderService).createFolder(7L, "学习");
    }

    @Test
    void createFolder_shouldRejectBlankName() throws Exception {
        mockMvc.perform(post("/api/users/me/favorite-folders")
                        .principal(authenticated("7"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
    }

    @Test
    void renameFolder_shouldPassFolderIdAndName() throws Exception {
        when(folderService.renameFolder(7L, 9L, "新名称")).thenReturn(folder("9", false));

        mockMvc.perform(patch("/api/users/me/favorite-folders/9")
                        .principal(authenticated("7"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"新名称\"}"))
                .andExpect(status().isOk());

        verify(folderService).renameFolder(7L, 9L, "新名称");
    }

    @Test
    void deleteFolder_shouldMapBusinessError() throws Exception {
        org.mockito.Mockito.doThrow(new BusinessException(ErrorCode.BAD_REQUEST, "默认收藏夹不能删除"))
                .when(folderService).deleteFolder(7L, 5L);

        mockMvc.perform(delete("/api/users/me/favorite-folders/5").principal(authenticated("7")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.BAD_REQUEST.getCode()));
    }

    @Test
    void deleteFolder_shouldReturnSuccess() throws Exception {
        mockMvc.perform(delete("/api/users/me/favorite-folders/9").principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(folderService).deleteFolder(7L, 9L);
    }

    @Test
    void listFolderVideos_shouldPassPagingAndFolder() throws Exception {
        VideoListItemVO item = new VideoListItemVO("3", "测试视频", "https://example.com/cover/3.jpg",
                120, 100L, "UP 主", LocalDateTime.of(2026, 11, 29, 10, 0));
        when(folderService.pageFolderVideos(7L, 9L, 2, 6))
                .thenReturn(new PageResult<>(List.of(item), 2, 6, 7, false));

        mockMvc.perform(get("/api/users/me/favorite-folders/9/videos?page=2&size=6")
                        .principal(authenticated("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.list[0].id").value("3"))
                .andExpect(jsonPath("$.data.page").value(2));

        verify(folderService).pageFolderVideos(7L, 9L, 2, 6);
    }

    @Test
    void getFolder_shouldMapNotOwnedTo404() throws Exception {
        when(folderService.getFolder(7L, 9L))
                .thenThrow(new BusinessException(ErrorCode.NOT_FOUND, "收藏夹不存在"));

        mockMvc.perform(get("/api/users/me/favorite-folders/9").principal(authenticated("7")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_FOUND.getCode()));
    }

    private FavoriteFolderVO folder(String id, boolean isDefault) {
        return new FavoriteFolderVO(id, isDefault ? "默认收藏夹" : "学习", isDefault, 0L,
                LocalDateTime.of(2026, 11, 29, 10, 0),
                LocalDateTime.of(2026, 11, 29, 10, 0));
    }

    private UsernamePasswordAuthenticationToken authenticated(String userId) {
        return new UsernamePasswordAuthenticationToken(userId, null, List.of());
    }
}
