package com.example.backend.storage;

import com.example.backend.config.AvatarProperties;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AvatarUrlResolverTest {

    @Test
    void shouldUseCdnBaseUrlWhenConfigured() {
        StorageService storage = mock(StorageService.class);
        AvatarProperties properties = new AvatarProperties();
        properties.setCdnBaseUrl("https://cdn.example.com/");
        AvatarUrlResolver resolver = new AvatarUrlResolver(storage, properties);

        assertThat(resolver.resolve("avatars/1/a.png"))
                .isEqualTo("https://cdn.example.com/avatars/1/a.png");
    }

    @Test
    void shouldFallbackToStoragePublicUrlWhenCdnMissing() {
        StorageService storage = mock(StorageService.class);
        when(storage.publicUrl("avatars/1/a.png"))
                .thenReturn("http://localhost:9000/bilibili-media/avatars/1/a.png");
        AvatarProperties properties = new AvatarProperties();
        AvatarUrlResolver resolver = new AvatarUrlResolver(storage, properties);

        assertThat(resolver.resolve("avatars/1/a.png"))
                .isEqualTo("http://localhost:9000/bilibili-media/avatars/1/a.png");
        assertThat(resolver.resolve(null)).isNull();
    }
}
