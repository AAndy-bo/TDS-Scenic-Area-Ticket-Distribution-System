package com.huangxin.tds.security;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 当前登录用户(写入 ThreadLocal, 由 AuthInterceptor 注入).
 * 对应 JWT 载荷: userId / roleCode / channelId / username.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {
    private Long userId;
    private String username;
    private String realName;
    private String roleCode;   // ADMIN / OPERATOR / CHANNEL
    private String roleName;
    private Long channelId;    // CHANNEL 角色必填, 其余为 null
}
