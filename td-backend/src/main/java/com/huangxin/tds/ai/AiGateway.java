package com.huangxin.tds.ai;

import com.huangxin.tds.common.BizException;
import com.huangxin.tds.common.ErrorCode;
import com.huangxin.tds.config.AiServiceProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * AI 微服务网关(规格书 14.6: AI 挂了不影响业务).
 *
 * <p>职责:
 * <ul>
 *   <li>服务间调用统一带 X-Internal-Token 鉴权;</li>
 *   <li>health() 探测 AI 就绪状态, 异常时返回 not ready(不抛错);</li>
 *   <li>post() 失败统一抛 AI_SERVICE_UNAVAILABLE, 由业务层决定是否降级.</li>
 * </ul>
 *
 * @author huangxin 2026-09
 */
@Slf4j
@Component
public class AiGateway {

    private final AiServiceProperties props;
    private final RestTemplate restTemplate;

    public AiGateway(AiServiceProperties props,
                     @Qualifier("aiRestTemplate") RestTemplate restTemplate) {
        this.props = props;
        this.restTemplate = restTemplate;
    }

    /** AI 服务健康探测(M0 三服务互通 & 前端看板用) */
    public AiHealth health() {
        try {
            Map<?, ?> resp = restTemplate.getForObject(props.getBaseUrl() + "/health", Map.class);
            boolean ready = resp != null && Boolean.TRUE.equals(resp.get("llmReady"));
            Object detail = resp == null ? "null" : resp.get("llm");
            return new AiHealth(ready, String.valueOf(detail));
        } catch (Exception e) {
            log.warn("ai health probe failed: {}", e.getMessage());
            return new AiHealth(false, e.getMessage());
        }
    }

    /** POST 调用 AI 服务(带内部 token) */
    public <T> T post(String path, Object body, Class<T> respType) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("X-Internal-Token", props.getInternalToken());
            HttpEntity<Object> req = new HttpEntity<>(body, headers);
            return restTemplate.postForObject(props.getBaseUrl() + path, req, respType);
        } catch (Exception e) {
            log.warn("ai call {} failed: {}", path, e.getMessage());
            throw new BizException(ErrorCode.AI_SERVICE_UNAVAILABLE);
        }
    }

    public record AiHealth(boolean ready, String detail) {
    }
}
