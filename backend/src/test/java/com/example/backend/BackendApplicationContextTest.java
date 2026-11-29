package com.example.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

/**
 * 应用上下文冒烟测试：真实加载全部组件、自动配置与 Bean 依赖，
 * 用于发现单元测试和 standalone MockMvc 无法覆盖的装配问题。
 *
 * <p>使用 H2 内存库并关闭 Flyway，不依赖本地 MySQL 与 MinIO。</p>
 */
@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:context-smoke;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "app.jwt.secret=0123456789abcdef0123456789abcdef",
        "app.processing.enabled=false",
        "app.upload.cleanup-initial-delay-ms=3600000",
        "app.upload.cleanup-interval-ms=3600000",
        "app.notification.sse.heartbeat-interval-ms=3600000"
})
class BackendApplicationContextTest {

    @Test
    void contextLoads() {
    }
}
