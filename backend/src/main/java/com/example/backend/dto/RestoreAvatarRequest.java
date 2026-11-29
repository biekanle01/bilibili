package com.example.backend.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 恢复历史头像请求：遵循 app_user.version 乐观锁。
 */
public record RestoreAvatarRequest(
        @NotNull(message = "version 不能为空")
        @Min(value = 0, message = "version 必须大于等于 0")
        Integer version) {
}
