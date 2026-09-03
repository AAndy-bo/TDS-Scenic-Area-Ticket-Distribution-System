package com.huangxin.tds.controller;

import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.common.Result;
import com.huangxin.tds.dto.AuditReq;
import com.huangxin.tds.entity.Channel;
import com.huangxin.tds.security.RequireRole;
import com.huangxin.tds.service.ChannelService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 渠道商管理(规格书 4.3.1 / 6.3.2).
 */
@RestController
@RequestMapping("/api/channel")
@RequiredArgsConstructor
public class ChannelController {

    private final ChannelService channelService;

    @RequireRole({"ADMIN", "OPERATOR"})
    @GetMapping("/page")
    public Result<PageResult<Channel>> page(@RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) Integer status,
                                             @RequestParam(defaultValue = "1") long page,
                                             @RequestParam(defaultValue = "10") long size) {
        return Result.ok(channelService.page(keyword, status, page, size));
    }

    @RequireRole({"ADMIN", "OPERATOR"})
    @GetMapping("/{id}")
    public Result<Channel> get(@PathVariable Long id) {
        return Result.ok(channelService.get(id));
    }

    @RequireRole({"ADMIN", "OPERATOR"})
    @PostMapping
    public Result<Void> save(@RequestBody Channel channel) {
        channelService.save(channel);
        return Result.ok();
    }

    @RequireRole({"ADMIN", "OPERATOR"})
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody Channel channel) {
        channel.setId(id);
        channelService.update(channel);
        return Result.ok();
    }

    @RequireRole("ADMIN")
    @PutMapping("/{id}/audit")
    public Result<Void> audit(@PathVariable Long id, @RequestBody AuditReq req) {
        channelService.audit(id, req);
        return Result.ok();
    }

    @RequireRole("ADMIN")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        channelService.changeStatus(id, status);
        return Result.ok();
    }
}
