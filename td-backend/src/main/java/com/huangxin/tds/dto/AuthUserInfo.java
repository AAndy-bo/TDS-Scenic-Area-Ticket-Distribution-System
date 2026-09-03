package com.huangxin.tds.dto;

import lombok.Data;

import java.util.List;

/**
 * 登录返回/当前用户信息(脱敏: 不含 password).
 * roles 为前端动态菜单/按钮权限计算用.
 */
@Data
public class AuthUserInfo {
    private Long userId;
    private String username;
    private String realName;
    private String roleCode;
    private String roleName;
    private Long channelId;
    private List<String> roles;
}
