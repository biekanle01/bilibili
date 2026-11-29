package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.dto.FavoriteFolderCountRow;
import com.example.backend.entity.UserFavoriteFolder;
import com.example.backend.entity.Video;
import com.example.backend.mapper.UserFavoriteFolderMapper;
import com.example.backend.mapper.VideoFavoriteMapper;
import com.example.backend.vo.FavoriteFolderVO;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoListItemVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserFavoriteFolderServiceImplTest {

    private UserFavoriteFolderMapper folderMapper;
    private VideoFavoriteMapper favoriteMapper;
    private UserFavoriteFolderServiceImpl folderService;

    @BeforeEach
    void setUp() {
        folderMapper = mock(UserFavoriteFolderMapper.class);
        favoriteMapper = mock(VideoFavoriteMapper.class);
        folderService = new UserFavoriteFolderServiceImpl(folderMapper, favoriteMapper);
    }

    @Test
    void ensureDefaultFolder_shouldCreateAndReturnId() {
        when(folderMapper.selectOne(any())).thenReturn(folder(5L, 7L, "默认收藏夹", true));

        long id = folderService.ensureDefaultFolder(7L);

        assertThat(id).isEqualTo(5L);
        verify(folderMapper).insertDefaultIgnore(7L, "默认收藏夹", "默认收藏夹");
    }

    @Test
    void listFolders_shouldMapCountsAndDefaultFlag() {
        when(folderMapper.selectOne(any())).thenReturn(folder(5L, 7L, "默认收藏夹", true));
        when(folderMapper.selectFoldersWithCount(7L)).thenReturn(List.of(
                row(5L, 7L, "默认收藏夹", 1, 3L),
                row(9L, 7L, "学习", 0, 0L)));

        List<FavoriteFolderVO> folders = folderService.listFolders(7L);

        assertThat(folders).hasSize(2);
        assertThat(folders.get(0).id()).isEqualTo("5");
        assertThat(folders.get(0).isDefault()).isTrue();
        assertThat(folders.get(0).videoCount()).isEqualTo(3L);
        assertThat(folders.get(1).isDefault()).isFalse();
    }

    @Test
    void createFolder_shouldInsertNormalFolder() {
        when(folderMapper.selectOne(any())).thenReturn(folder(5L, 7L, "默认收藏夹", true));
        when(folderMapper.insert(any(UserFavoriteFolder.class))).thenAnswer(invocation -> {
            UserFavoriteFolder inserted = invocation.getArgument(0);
            inserted.setId(10L);
            return 1;
        });
        when(folderMapper.selectById(10L)).thenReturn(folder(10L, 7L, "学习", false));

        FavoriteFolderVO created = folderService.createFolder(7L, " 学习 ");

        assertThat(created.id()).isEqualTo("10");
        assertThat(created.name()).isEqualTo("学习");
        assertThat(created.isDefault()).isFalse();
        assertThat(created.videoCount()).isZero();
    }

    @Test
    void createFolder_shouldRejectDuplicateName() {
        when(folderMapper.selectOne(any())).thenReturn(folder(5L, 7L, "默认收藏夹", true));
        when(folderMapper.insert(any(UserFavoriteFolder.class)))
                .thenThrow(new DuplicateKeyException("uk_user_favorite_folder_name"));

        BusinessException exception = exceptionOf(() -> folderService.createFolder(7L, "学习"));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CONFLICT);
    }

    @Test
    void createFolder_shouldRejectBlankAndTooLongNames() {
        when(folderMapper.selectOne(any())).thenReturn(folder(5L, 7L, "默认收藏夹", true));

        assertThat(exceptionOf(() -> folderService.createFolder(7L, "   ")).getErrorCode())
                .isEqualTo(ErrorCode.BAD_REQUEST);
        assertThat(exceptionOf(() -> folderService.createFolder(7L, "a".repeat(21))).getErrorCode())
                .isEqualTo(ErrorCode.BAD_REQUEST);
        verify(folderMapper, never()).insert(any(UserFavoriteFolder.class));
    }

    @Test
    void renameFolder_shouldRenameNormalFolder() {
        when(folderMapper.selectById(9L)).thenReturn(folder(9L, 7L, "旧名称", false),
                folder(9L, 7L, "新名称", false));
        when(folderMapper.countVisibleVideos(7L, 9L)).thenReturn(2L);

        FavoriteFolderVO renamed = folderService.renameFolder(7L, 9L, " 新名称 ");

        assertThat(renamed.name()).isEqualTo("新名称");
        assertThat(renamed.videoCount()).isEqualTo(2L);
        verify(folderMapper).updateById(any(UserFavoriteFolder.class));
    }

    @Test
    void renameFolder_shouldRejectDefaultFolder() {
        when(folderMapper.selectById(5L)).thenReturn(folder(5L, 7L, "默认收藏夹", true));

        BusinessException exception = exceptionOf(() -> folderService.renameFolder(7L, 5L, "新名称"));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(folderMapper, never()).updateById(any(UserFavoriteFolder.class));
    }

    @Test
    void renameFolder_shouldRejectOtherUsersFolder() {
        when(folderMapper.selectById(9L)).thenReturn(folder(9L, 8L, "别人的", false));

        BusinessException exception = exceptionOf(() -> folderService.renameFolder(7L, 9L, "新名称"));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void renameFolder_shouldRejectDuplicateName() {
        when(folderMapper.selectById(9L)).thenReturn(folder(9L, 7L, "旧名称", false));
        when(folderMapper.updateById(any(UserFavoriteFolder.class)))
                .thenThrow(new DuplicateKeyException("uk_user_favorite_folder_name"));

        BusinessException exception = exceptionOf(() -> folderService.renameFolder(7L, 9L, "已存在"));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CONFLICT);
    }

    @Test
    void deleteFolder_shouldMoveFavoritesToDefaultFolder() {
        when(folderMapper.selectById(9L)).thenReturn(folder(9L, 7L, "学习", false));
        when(folderMapper.selectOne(any())).thenReturn(folder(5L, 7L, "默认收藏夹", true));

        folderService.deleteFolder(7L, 9L);

        verify(favoriteMapper).moveFavoritesToFolder(7L, 9L, 5L);
        verify(folderMapper).deleteById(9L);
    }

    @Test
    void deleteFolder_shouldRejectDefaultFolder() {
        when(folderMapper.selectById(5L)).thenReturn(folder(5L, 7L, "默认收藏夹", true));

        BusinessException exception = exceptionOf(() -> folderService.deleteFolder(7L, 5L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(favoriteMapper, never()).moveFavoritesToFolder(anyLong(), anyLong(), anyLong());
        verify(folderMapper, never()).deleteById(anyLong());
    }

    @Test
    void deleteFolder_shouldRejectOtherUsersFolder() {
        when(folderMapper.selectById(9L)).thenReturn(folder(9L, 8L, "别人的", false));

        BusinessException exception = exceptionOf(() -> folderService.deleteFolder(7L, 9L));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void getFolder_shouldReturnCount() {
        when(folderMapper.selectById(9L)).thenReturn(folder(9L, 7L, "学习", false));
        when(folderMapper.countVisibleVideos(7L, 9L)).thenReturn(4L);

        FavoriteFolderVO detail = folderService.getFolder(7L, 9L);

        assertThat(detail.id()).isEqualTo("9");
        assertThat(detail.videoCount()).isEqualTo(4L);
    }

    @Test
    void pageFolderVideos_shouldMapRowsAndPagingInfo() {
        when(folderMapper.selectById(9L)).thenReturn(folder(9L, 7L, "学习", false));
        Page<Video> mockPage = new Page<>(1, 12, 1);
        mockPage.setRecords(List.of(video(3L, "视频三")));
        when(favoriteMapper.selectFavoriteVideos(any(), eq(7L), eq(9L))).thenReturn(mockPage);

        PageResult<VideoListItemVO> result = folderService.pageFolderVideos(7L, 9L, 1, 12);

        assertThat(result.list()).hasSize(1);
        assertThat(result.list().get(0).id()).isEqualTo("3");
        assertThat(result.total()).isEqualTo(1);
        assertThat(result.hasMore()).isFalse();
    }

    @Test
    void pageFolderVideos_shouldRejectOtherUsersFolder() {
        when(folderMapper.selectById(9L)).thenReturn(folder(9L, 8L, "别人的", false));

        BusinessException exception = exceptionOf(() -> folderService.pageFolderVideos(7L, 9L, 1, 12));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        verify(favoriteMapper, never()).selectFavoriteVideos(any(), anyLong(), anyLong());
    }

    private UserFavoriteFolder folder(long id, long userId, String name, boolean isDefault) {
        UserFavoriteFolder folder = new UserFavoriteFolder();
        folder.setId(id);
        folder.setUserId(userId);
        folder.setName(name);
        folder.setNameNormalized(name.toLowerCase());
        folder.setIsDefault(isDefault ? (byte) 1 : (byte) 0);
        folder.setCreatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
        folder.setUpdatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
        return folder;
    }

    private FavoriteFolderCountRow row(long id, long userId, String name, int isDefault, long videoCount) {
        FavoriteFolderCountRow row = new FavoriteFolderCountRow();
        row.setId(id);
        row.setUserId(userId);
        row.setName(name);
        row.setIsDefault(isDefault);
        row.setVideoCount(videoCount);
        row.setCreatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
        row.setUpdatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
        return row;
    }

    private Video video(long id, String title) {
        Video video = new Video();
        video.setId(id);
        video.setTitle(title);
        video.setCoverUrl("https://example.com/cover/" + id + ".jpg");
        video.setDurationSec(120);
        video.setPlayCount(100L);
        video.setUpName("UP 主");
        video.setProcessingStatus(VideoProcessingStatus.COMPLETED.name());
        video.setCreatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
        video.setIsDeleted(0);
        return video;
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
