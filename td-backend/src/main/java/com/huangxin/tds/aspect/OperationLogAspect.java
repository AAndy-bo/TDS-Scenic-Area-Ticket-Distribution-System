package com.huangxin.tds.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.huangxin.tds.annotation.OperationLog;
import com.huangxin.tds.common.BizException;
import com.huangxin.tds.entity.SysOperationLog;
import com.huangxin.tds.mapper.SysOperationLogMapper;
import com.huangxin.tds.security.AuthContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Arrays;

/**
 * 操作日志切面(规格书 6.7). 围绕 @OperationLog 方法记录入参(密码脱敏)/结果/耗时.
 * 自身异常不影响业务(全部 try-catch).
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperationLogAspect {

    private final SysOperationLogMapper logMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Around("@annotation(opLog)")
    public Object around(ProceedingJoinPoint pjp, OperationLog opLog) throws Throwable {
        long start = System.currentTimeMillis();
        String method = pjp.getSignature().getDeclaringType().getSimpleName() + "."
                + pjp.getSignature().getName();
        String params = maskParams(pjp.getArgs());
        String ip = clientIp();
        Integer resultCode = 0;
        String errMsg = null;
        try {
            return pjp.proceed();
        } catch (BizException e) {
            resultCode = e.getCode();
            errMsg = e.getMessage();
            throw e;
        } catch (Throwable t) {
            resultCode = 1;
            errMsg = t.getMessage();
            throw t;
        } finally {
            try {
                SysOperationLog rec = new SysOperationLog();
                rec.setUserId(AuthContext.getUserId());
                rec.setUsername(AuthContext.get() == null ? null : AuthContext.get().getUsername());
                rec.setModule(opLog.module());
                rec.setOperation(opLog.operation());
                rec.setMethod(method);
                rec.setParams(params);
                rec.setResultCode(resultCode);
                rec.setIp(ip);
                rec.setCostMs((int) (System.currentTimeMillis() - start));
                logMapper.insert(rec);
            } catch (Exception e) {
                log.warn("write operation log failed: {}", e.getMessage());
            }
        }
    }

    private String maskParams(Object[] args) {
        try {
            String json = objectMapper.writeValueAsString(args);
            // 脱敏 password / newPassword 字段
            json = json.replaceAll("\"(password|newPassword|oldPassword)\"\\s*:\\s*\"[^\"]*\"",
                    "\"$1\":\"******\"");
            return json.length() > 500 ? json.substring(0, 500) : json;
        } catch (Exception e) {
            return Arrays.toString(args);
        }
    }

    private String clientIp() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) return null;
            HttpServletRequest req = attrs.getRequest();
            return req.getRemoteAddr();
        } catch (Exception e) {
            return null;
        }
    }
}
