package com.huangxin.tds.security;

/**
 * 登录用户上下文(ThreadLocal).
 * AuthInterceptor 在请求开始时 set, 请求结束(afterCompletion) clear.
 * Service 层通过 AuthContext.get() 获取当前用户, 实现数据权限(channel 隔离).
 */
public class AuthContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    public static Long getUserId() {
        LoginUser u = HOLDER.get();
        return u == null ? null : u.getUserId();
    }

    public static String getRoleCode() {
        LoginUser u = HOLDER.get();
        return u == null ? null : u.getRoleCode();
    }

    public static Long getChannelId() {
        LoginUser u = HOLDER.get();
        return u == null ? null : u.getChannelId();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
