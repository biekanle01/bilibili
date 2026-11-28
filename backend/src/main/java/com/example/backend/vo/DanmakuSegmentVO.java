package com.example.backend.vo;

import java.util.List;

/**
 * 指定时间窗口内的弹幕列表。
 */
public record DanmakuSegmentVO(List<DanmakuVO> list, long fromMs, long toMs, boolean hasMore) {
}
