package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 收藏夹列表查询行：收藏夹基本信息与有效视频数量。
 */
@Data
public class FavoriteFolderCountRow {

    private Long id;

    private Long userId;

    private String name;

    private Integer isDefault;

    private Long videoCount;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
