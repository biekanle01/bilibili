package com.example.backend.vo;

import java.util.List;

/**
 * 通用分页结果。
 */
public record PageResult<T>(List<T> list, long page, long size, long total, boolean hasMore) {
}
