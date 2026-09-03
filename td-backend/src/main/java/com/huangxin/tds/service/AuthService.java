package com.huangxin.tds.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.huangxin.tds.common.BizException;
import com.huangxin.tds.common.ErrorCode;
import com.huangxin.tds.dto.AuthUserInfo;
import com.huangxin.tds.dto.ChangePasswordReq;
import com.huangxin.tds.dto.LoginReq;
import com.huangxin.tds.dto.LoginResp;
import com.huangxin.tds.entity.SysLoginLog;
import com.huangxin.tds.entity.SysRole;
import com.huangxin.tds.entity.SysUser;
import com.huangxin.tds.entity.SysUserRole;
import com.huangxin.tds.mapper.SysLoginLogMapper;
import com.huangxin.tds.mapper.SysRoleMapper;
import com.huangxin.tds.mapper.SysUserMapper;
import com.huangxin.tds.mapper.SysUserRoleMapper;
import com.huangxin.tds.security.AuthContext;
import com.huangxin.tds.security.JwtUtil;
import com.huangxin.tds.security.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * 认证服务(规格书 阶段3 / 6.3): 登录/登出/改密/当前用户.
 * 登录锁定: 近 10 分钟失败 >= 5 次锁定(规格书 4.1.2 / T02).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final int LOCK_FAIL_THRESHOLD = 5;
    private static final int LOCK_WINDOW_MINUTES = 10;

    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRoleMapper roleMapper;
    private final SysLoginLogMapper loginLogMapper;
    private final JwtUtil jwtUtil;

    private final BCryptPasswordEncoder bCrypt = new BCryptPasswordEncoder();

    /** 登录: 返回 token + 用户信息 */
    public LoginResp login(LoginReq req) {
        String username = req.getUsername();
        // 先判锁定(基于用户名, 无论账号是否存在)
        if (recentFailCount(username) >= LOCK_FAIL_THRESHOLD) {
            writeLoginLog(username, 0, "账号锁定(近10分钟失败过多)");
            throw new BizException(ErrorCode.ACCOUNT_LOCKED);
        }
        SysUser user = userMapper.selectOne(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username));
        if (user == null) {
            writeLoginLog(username, 0, "用户不存在");
            throw new BizException(ErrorCode.PASSWORD_ERROR);
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            writeLoginLog(username, 0, "账号禁用");
            throw new BizException(ErrorCode.ACCOUNT_DISABLED);
        }
        if (!bCrypt.matches(req.getPassword(), user.getPassword())) {
            writeLoginLog(username, 0, "密码错误");
            if (recentFailCount(username) >= LOCK_FAIL_THRESHOLD) {
                throw new BizException(ErrorCode.ACCOUNT_LOCKED);
            }
            throw new BizException(ErrorCode.PASSWORD_ERROR);
        }
        // 成功
        writeLoginLog(username, 1, "登录成功");
        LoginUser lu = buildLoginUser(user);
        String token = jwtUtil.generate(lu);
        LoginResp resp = new LoginResp();
        resp.setToken(token);
        resp.setUser(toUserInfo(lu));
        return resp;
    }

    /** 当前用户(供 /api/auth/me) */
    public AuthUserInfo me() {
        LoginUser cur = AuthContext.get();
        if (cur == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        SysUser user = userMapper.selectById(cur.getUserId());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return toUserInfo(buildLoginUser(user));
    }

    /** 修改密码 */
    public void changePassword(ChangePasswordReq req) {
        Long userId = AuthContext.getUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null || !bCrypt.matches(req.getOldPassword(), user.getPassword())) {
            throw new BizException(ErrorCode.PASSWORD_ERROR);
        }
        SysUser upd = new SysUser();
        upd.setId(userId);
        upd.setPassword(bCrypt.encode(req.getNewPassword()));
        userMapper.updateById(upd);
    }

    // ---- 内部工具 ----

    private long recentFailCount(String username) {
        return loginLogMapper.selectCount(Wrappers.<SysLoginLog>lambdaQuery()
                .eq(SysLoginLog::getUsername, username)
                .eq(SysLoginLog::getSuccess, 0)
                .ge(SysLoginLog::getCreateTime, LocalDateTime.now().minusMinutes(LOCK_WINDOW_MINUTES)));
    }

    private void writeLoginLog(String username, int success, String msg) {
        SysLoginLog log = new SysLoginLog();
        log.setUsername(username);
        log.setLoginType(1);
        log.setSuccess(success);
        log.setMsg(msg);
        loginLogMapper.insert(log);
    }

    private LoginUser buildLoginUser(SysUser user) {
        SysUserRole ur = userRoleMapper.selectOne(
                Wrappers.<SysUserRole>lambdaQuery().eq(SysUserRole::getUserId, user.getId()));
        String roleCode = null, roleName = null;
        if (ur != null) {
            SysRole role = roleMapper.selectById(ur.getRoleId());
            if (role != null) {
                roleCode = role.getRoleCode();
                roleName = role.getRoleName();
            }
        }
        return LoginUser.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .roleCode(roleCode)
                .roleName(roleName)
                .channelId(user.getChannelId())
                .build();
    }

    private AuthUserInfo toUserInfo(LoginUser lu) {
        AuthUserInfo info = new AuthUserInfo();
        info.setUserId(lu.getUserId());
        info.setUsername(lu.getUsername());
        info.setRealName(lu.getRealName());
        info.setRoleCode(lu.getRoleCode());
        info.setRoleName(lu.getRoleName());
        info.setChannelId(lu.getChannelId());
        info.setRoles(lu.getRoleCode() == null ? Collections.emptyList()
                : List.of(lu.getRoleCode()));
        return info;
    }
}
