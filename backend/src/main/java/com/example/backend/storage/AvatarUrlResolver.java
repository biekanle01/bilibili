package com.example.backend.storage;

import com.example.backend.config.AvatarProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 统一头像 URL 构造：配置 CDN 时使用 CDN 根地址，否则回退对象存储公开地址。
 * 业务代码不得再自行拼接 MinIO 地址。
 */
@Component
@RequiredArgsConstructor
public class AvatarUrlResolver {

    private final StorageService storageService;
    private final AvatarProperties avatarProperties;

    public String resolve(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return null;
        }
        String cdnBaseUrl = avatarProperties.getCdnBaseUrl();
        if (cdnBaseUrl != null && !cdnBaseUrl.isBlank()) {
            String base = cdnBaseUrl.endsWith("/")
                    ? cdnBaseUrl.substring(0, cdnBaseUrl.length() - 1)
                    : cdnBaseUrl;
            return base + "/" + objectKey;
        }
        return storageService.publicUrl(objectKey);
    }
}
