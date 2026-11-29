package com.orange.resume.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger / OpenAPI 文档配置
 */
@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME = "bearer";

    @Bean
    public OpenAPI orangeResumeOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("🍊 橙子简历 - Java 后端 API")
                        .version("1.0.0")
                        .description("统一响应格式：{ code, message, data }，code=0 表示成功。"))
                .components(new Components().addSecuritySchemes(SECURITY_SCHEME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("登录后获取的 accessToken")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME));
    }
}
