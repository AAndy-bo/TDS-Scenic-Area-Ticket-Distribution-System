package com.huangxin.tds.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger/OpenAPI 配置(规格书 14.5: 以后端 swagger 为接口契约唯一来源, M0 即引入).
 *
 * @author huangxin 2026-09
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI tdsOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("TDS 景区门票分销系统 API")
                .description("接口契约唯一来源(规格书 14.5)。所有接口以本 swagger 为准。")
                .version("1.0.0"));
    }
}
