package com.huangxin.tds.controller;

import com.huangxin.tds.common.Result;
import com.huangxin.tds.dto.AuthUserInfo;
import com.huangxin.tds.dto.ChangePasswordReq;
import com.huangxin.tds.dto.LoginReq;
import com.huangxin.tds.dto.LoginResp;
import com.huangxin.tds.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口(规格书 6.3): login / logout / me / password.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Result<LoginResp> login(@Valid @RequestBody LoginReq req) {
        return Result.ok(authService.login(req));
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        // JWT 无状态, 服务端不持有; 前端清除 token 即可
        return Result.ok();
    }

    @GetMapping("/me")
    public Result<AuthUserInfo> me() {
        return Result.ok(authService.me());
    }

    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordReq req) {
        authService.changePassword(req);
        return Result.ok();
    }
}
