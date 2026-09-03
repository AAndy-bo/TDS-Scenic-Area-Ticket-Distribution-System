package com.huangxin.tds.controller;

import com.huangxin.tds.common.Result;
import com.huangxin.tds.config.AiServiceProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查: 验证 Java 服务 - MySQL - AI 微服务三方连通性(M0 验收项)
 *
 * @author huangxin 2026-09
 */
@Slf4j
@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
public class HealthController {

    private final JdbcTemplate jdbcTemplate;
    private final RestTemplate aiRestTemplate;
    private final AiServiceProperties aiProps;

    @GetMapping
    public Result<Map<String, Object>> health() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("service", "tds-backend");
        info.put("status", "UP");

        // MySQL 连通性
        try {
            Integer cnt = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='ticket_distribution'",
                    Integer.class);
            info.put("mysql", "UP, tables=" + cnt);
        } catch (Exception e) {
            info.put("mysql", "DOWN: " + e.getMessage());
        }

        // td-ai-service 连通性(失败不阻塞, 仅报告)
        try {
            var headers = new org.springframework.http.HttpHeaders();
            headers.set("X-Internal-Token", aiProps.getInternalToken());
            var resp = aiRestTemplate.exchange(
                    aiProps.getBaseUrl() + "/health",
                    org.springframework.http.HttpMethod.GET,
                    new org.springframework.http.HttpEntity<>(headers),
                    Map.class);
            info.put("aiService", resp.getBody());
        } catch (Exception e) {
            info.put("aiService", "DOWN: " + e.getMessage());
        }
        return Result.ok(info);
    }
}
