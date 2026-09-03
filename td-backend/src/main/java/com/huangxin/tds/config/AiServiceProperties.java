package com.huangxin.tds.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * AI 微服务连接配置(td-ai-service)
 *
 * @author huangxin 2026-09
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "tds.ai")
public class AiServiceProperties {

    private String baseUrl;
    private String internalToken;
    private long timeoutMs;

    @Bean
    public RestTemplate aiRestTemplate() {
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout((int) timeoutMs);
        return new RestTemplate(factory);
    }
}
