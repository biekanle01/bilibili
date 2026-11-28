package com.example.backend.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 观看历史联表查询行，仅用于 Mapper 到 VO 的转换。
 */
@Data
public class WatchHistoryRow {

    private Long id;

    private Long videoId;

    private String title;

    private String coverUrl;

    private String upName;

    private Integer durationSec;

    private Integer progressSeconds;

    private LocalDateTime lastWatchedAt;
}
