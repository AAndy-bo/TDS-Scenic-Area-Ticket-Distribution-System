package com.huangxin.tds.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.huangxin.tds.annotation.OperationLog;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huangxin.tds.common.BizException;
import com.huangxin.tds.common.ErrorCode;
import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.dto.UserForm;
import com.huangxin.tds.dto.UserVO;
import com.huangxin.tds.entity.SysRole;
import com.huangxin.tds.entity.SysUser;
import com.huangxin.tds.entity.SysUserRole;
import com.huangxin.tds.mapper.SysRoleMapper;
import com.huangxin.tds.mapper.SysUserMapper;
import com.huangxin.tds.mapper.SysUserRoleMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户管理(规格书 6.3, ADMIN 专属). 密码 BCrypt 存储.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private static final String DEFAULT_PASSWORD = "123456";

    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRoleMapper roleMapper;

    private final BCryptPasswordEncoder bCrypt = new BCryptPasswordEncoder();

    /** 用户分页(脱敏 password, 附带角色) */
    public PageResult<UserVO> page(String keyword, Integer status, long page, long size) {
        var q = Wrappers.<SysUser>lambdaQuery()
                .like(StringUtils.hasText(keyword), SysUser::getUsername, keyword)
                .eq(status != null, SysUser::getStatus, status)
                .orderByDesc(SysUser::getId);
        IPage<SysUser> pg = userMapper.selectPage(new Page<>(page, size), q);
        List<UserVO> list = new ArrayList<>();
        for (SysUser u : pg.getRecords()) {
            list.add(toVO(u));
        }
        return new PageResult<>(pg.getTotal(), list);
    }

    @OperationLog(module = "用户", operation = "新增用户")
    @Transactional
    public void save(UserForm form) {
        long cnt = userMapper.selectCount(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, form.getUsername()));
        if (cnt > 0) {
            throw new BizException(ErrorCode.USERNAME_EXISTS);
        }
        if ("CHANNEL".equals(form.getRoleCode()) && form.getChannelId() == null) {
            throw new BizException(ErrorCode.CHANNEL_FROZEN.getCode(), "渠道商用户必须绑定渠道");
        }
        SysUser u = new SysUser();
        u.setUsername(form.getUsername());
        u.setRealName(form.getRealName());
        u.setPhone(form.getPhone());
        u.setStatus(form.getStatus() == null ? 1 : form.getStatus());
        u.setChannelId(form.getChannelId());
        u.setPassword(bCrypt.encode(StringUtils.hasText(form.getPassword()) ? form.getPassword() : DEFAULT_PASSWORD));
        userMapper.insert(u);
        bindRole(u.getId(), form.getRoleCode());
    }

    @OperationLog(module = "用户", operation = "修改用户")
    @Transactional
    public void update(UserForm form) {
        if (form.getId() == null) {
            throw new BizException(ErrorCode.UNKNOWN.getCode(), "用户ID不能为空");
        }
        SysUser u = userMapper.selectById(form.getId());
        if (u == null) {
            throw new BizException(ErrorCode.UNKNOWN.getCode(), "用户不存在");
        }
        if (StringUtils.hasText(form.getRealName())) u.setRealName(form.getRealName());
        if (StringUtils.hasText(form.getPhone())) u.setPhone(form.getPhone());
        if (form.getStatus() != null) u.setStatus(form.getStatus());
        if (form.getChannelId() != null) u.setChannelId(form.getChannelId());
        userMapper.updateById(u);
        bindRole(form.getId(), form.getRoleCode());
    }

    @OperationLog(module = "用户", operation = "删除用户")
    @Transactional
    public void delete(Long id) {
        userMapper.deleteById(id);
        userRoleMapper.delete(Wrappers.<SysUserRole>lambdaQuery().eq(SysUserRole::getUserId, id));
    }

    @OperationLog(module = "用户", operation = "启禁用用户")
    public void changeStatus(Long id, Integer status) {
        SysUser u = new SysUser();
        u.setId(id);
        u.setStatus(status);
        userMapper.updateById(u);
    }

    @OperationLog(module = "用户", operation = "重置密码")
    public void resetPassword(Long id) {
        SysUser u = new SysUser();
        u.setId(id);
        u.setPassword(bCrypt.encode(DEFAULT_PASSWORD));
        userMapper.updateById(u);
    }

    // ---- 内部 ----

    private void bindRole(Long userId, String roleCode) {
        SysRole role = roleMapper.selectOne(Wrappers.<SysRole>lambdaQuery().eq(SysRole::getRoleCode, roleCode));
        if (role == null) {
            throw new BizException(ErrorCode.UNKNOWN.getCode(), "角色不存在: " + roleCode);
        }
        userRoleMapper.delete(Wrappers.<SysUserRole>lambdaQuery().eq(SysUserRole::getUserId, userId));
        SysUserRole ur = new SysUserRole();
        ur.setUserId(userId);
        ur.setRoleId(role.getId());
        userRoleMapper.insert(ur);
    }

    private UserVO toVO(SysUser u) {
        UserVO vo = new UserVO();
        vo.setId(u.getId());
        vo.setUsername(u.getUsername());
        vo.setRealName(u.getRealName());
        vo.setPhone(u.getPhone());
        vo.setStatus(u.getStatus());
        vo.setChannelId(u.getChannelId());
        vo.setCreateTime(u.getCreateTime());
        SysUserRole ur = userRoleMapper.selectOne(
                Wrappers.<SysUserRole>lambdaQuery().eq(SysUserRole::getUserId, u.getId()));
        if (ur != null) {
            SysRole role = roleMapper.selectById(ur.getRoleId());
            if (role != null) {
                vo.setRoleCode(role.getRoleCode());
                vo.setRoleName(role.getRoleName());
            }
        }
        return vo;
    }
}
