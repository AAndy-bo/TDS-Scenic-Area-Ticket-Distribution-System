package com.huangxin.tds.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huangxin.tds.annotation.OperationLog;
import com.huangxin.tds.common.BizException;
import com.huangxin.tds.common.ErrorCode;
import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.dto.AuditReq;
import com.huangxin.tds.entity.Channel;
import com.huangxin.tds.entity.SysRole;
import com.huangxin.tds.entity.SysUser;
import com.huangxin.tds.entity.SysUserRole;
import com.huangxin.tds.mapper.ChannelMapper;
import com.huangxin.tds.mapper.SysRoleMapper;
import com.huangxin.tds.mapper.SysUserMapper;
import com.huangxin.tds.mapper.SysUserRoleMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 渠道商管理(规格书 4.3.1). 审核通过自动建 CHANNEL 账号, 初始密码=手机号后6位(T05).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChannelService {

    private final ChannelMapper channelMapper;
    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRoleMapper roleMapper;

    private final BCryptPasswordEncoder bCrypt = new BCryptPasswordEncoder();

    /** 0待审核 1正常 2驳回 3冻结 */
    public PageResult<Channel> page(String keyword, Integer status, long page, long size) {
        var q = Wrappers.<Channel>lambdaQuery()
                .like(StringUtils.hasText(keyword), Channel::getChannelName, keyword)
                .eq(status != null, Channel::getStatus, status)
                .orderByDesc(Channel::getId);
        var pg = channelMapper.selectPage(new Page<>(page, size), q);
        return new PageResult<>(pg.getTotal(), pg.getRecords());
    }

    public Channel get(Long id) {
        return channelMapper.selectById(id);
    }

    @OperationLog(module = "渠道商", operation = "新增渠道商")
    public void save(Channel channel) {
        long cnt = channelMapper.selectCount(Wrappers.<Channel>lambdaQuery().eq(Channel::getChannelName, channel.getChannelName()));
        if (cnt > 0) throw new BizException(ErrorCode.CHANNEL_NAME_EXISTS);
        if (channel.getStatus() == null) channel.setStatus(0); // 新增默认待审核
        channelMapper.insert(channel);
    }

    @OperationLog(module = "渠道商", operation = "编辑渠道商")
    public void update(Channel channel) {
        if (channel.getId() == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "渠道ID不能为空");
        if (channelMapper.selectById(channel.getId()) == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "渠道商不存在");
        channelMapper.updateById(channel);
    }

    @OperationLog(module = "渠道商", operation = "审核")
    @Transactional
    public void audit(Long id, AuditReq req) {
        Channel c = channelMapper.selectById(id);
        if (c == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "渠道商不存在");
        if (c.getStatus() != 0) throw new BizException(ErrorCode.CHANNEL_AUDITED);
        if (Boolean.FALSE.equals(req.getApproved())) {
            if (!StringUtils.hasText(req.getRejectReason()))
                throw new BizException(ErrorCode.UNKNOWN.getCode(), "驳回须填写理由");
            c.setStatus(2);
            c.setRejectReason(req.getRejectReason());
            channelMapper.updateById(c);
            return;
        }
        // 通过: 置正常 + 自动建 CHANNEL 账号
        c.setStatus(1);
        channelMapper.updateById(c);
        createChannelAccount(c);
    }

    @OperationLog(module = "渠道商", operation = "冻结/解冻")
    public void changeStatus(Long id, Integer status) {
        Channel c = channelMapper.selectById(id);
        if (c == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "渠道商不存在");
        c.setStatus(status);
        channelMapper.updateById(c);
    }

    /** 审核通过自动建 CHANNEL 账号: 用户名 ch{id}, 初始密码=手机号后6位 */
    @Transactional
    public void createChannelAccount(Channel c) {
        String username = "ch" + c.getId();
        if (userMapper.selectCount(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username)) > 0) return;
        String phone = c.getContactPhone() == null ? "" : c.getContactPhone();
        String pwd = phone.length() >= 6 ? phone.substring(phone.length() - 6) : phone;
        SysUser u = new SysUser();
        u.setUsername(username);
        u.setRealName(c.getContactName());
        u.setPhone(c.getContactPhone());
        u.setChannelId(c.getId());
        u.setStatus(1);
        u.setPassword(bCrypt.encode(pwd));
        userMapper.insert(u);
        bindRole(u.getId(), "CHANNEL");
        log.info("渠道商 {} 审核通过, 自动创建账号 {} (初始密码=手机号后6位)", c.getChannelName(), username);
    }

    private void bindRole(Long userId, String roleCode) {
        SysRole role = roleMapper.selectOne(Wrappers.<SysRole>lambdaQuery().eq(SysRole::getRoleCode, roleCode));
        if (role == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "角色不存在: " + roleCode);
        userRoleMapper.delete(Wrappers.<SysUserRole>lambdaQuery().eq(SysUserRole::getUserId, userId));
        SysUserRole ur = new SysUserRole();
        ur.setUserId(userId);
        ur.setRoleId(role.getId());
        userRoleMapper.insert(ur);
    }
}
