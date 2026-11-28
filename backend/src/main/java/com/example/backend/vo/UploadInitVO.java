package com.example.backend.vo;

import java.util.Map;

/**
 * 上传凭证：预签名 URL、任务 ID、有效期与必要请求头。
 */
public record UploadInitVO(
        String uploadId,
        String uploadUrl,
        int expiresInSeconds,
        Map<String, String> requiredHeaders) {
}
