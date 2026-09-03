package com.huangxin.tds.dto;

import lombok.Data;

/** 登录响应: token + 用户信息(前端分别存入 localStorage 与 auth store) */
@Data
public class LoginResp {
    private String token;
    private AuthUserInfo user;
}
