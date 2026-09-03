package com.huangxin.tds.security;

import com.huangxin.tds.common.BizException;
import com.huangxin.tds.common.ErrorCode;
import com.huangxin.tds.common.ForbiddenException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 认证/鉴权拦截器(规格书 6.5).
 * 1. 校验 Authorization: Bearer <token>(缺失/失效 -> 1000 未登录);
 * 2. 解析 JWT 写入 AuthContext(供 Service 做渠道数据隔离);
 * 3. 校验 @RequireRole(不满足 -> 越权 403).
 *
 * <p>注册见 WebConfig: 拦截 /api/**, 放行 /api/auth/login 与 /api/health.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private static final String AUTH_PREFIX = "Bearer ";

    private final JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod)) {
            return true; // 静态资源 / 健康检查等
        }
        String token = resolveToken(request);
        if (!StringUtils.hasText(token)) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (jwtUtil.isExpired(token)) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        LoginUser user = jwtUtil.parse(token);
        AuthContext.set(user);

        // 角色校验
        RequireRole roleAnno = findRequireRole((HandlerMethod) handler);
        if (roleAnno != null) {
            boolean ok = false;
            for (String r : roleAnno.value()) {
                if (r.equals(user.getRoleCode())) {
                    ok = true;
                    break;
                }
            }
            if (!ok) {
                throw new ForbiddenException("需要角色: " + String.join("/", roleAnno.value()));
            }
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        AuthContext.clear();
    }

    private String resolveToken(HttpServletRequest request) {
        String h = request.getHeader("Authorization");
        if (StringUtils.hasText(h) && h.startsWith(AUTH_PREFIX)) {
            return h.substring(AUTH_PREFIX.length()).trim();
        }
        return null;
    }

    private RequireRole findRequireRole(HandlerMethod hm) {
        RequireRole m = hm.getMethodAnnotation(RequireRole.class);
        if (m != null) return m;
        return hm.getBeanType().getAnnotation(RequireRole.class);
    }
}
