package com.example.backend.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 文档配置，供 Swagger UI 与前端 Orval 代码生成使用。
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI videoOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Bilibili MVP API")
                        .description("复刻 B 站 MVP：视频浏览与播放、账号体系接口")
                        .version("v1.1.0"))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
