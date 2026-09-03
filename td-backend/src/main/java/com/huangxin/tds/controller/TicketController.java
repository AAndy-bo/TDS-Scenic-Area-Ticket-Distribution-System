package com.huangxin.tds.controller;

import com.huangxin.tds.common.Result;
import com.huangxin.tds.entity.TicketCode;
import com.huangxin.tds.security.RequireRole;
import com.huangxin.tds.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;

/**
 * 票码与核销接口(规格书 6.3.5). 票码列表(数据权限); OPERATOR 核销.
 */
@RestController
@RequestMapping("/api/ticket")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;

    @GetMapping("/page")
    public Result<?> page(@RequestParam(required = false) String ticketCode,
                          @RequestParam(required = false) String travelDate,
                          @RequestParam(required = false) Integer status,
                          @RequestParam long page,
                          @RequestParam long size) {
        // 前端未选日期时会传空串, 不能直接 parse
        LocalDate td = StringUtils.hasText(travelDate) ? LocalDate.parse(travelDate) : null;
        return Result.ok(ticketService.page(ticketCode, td, status, page, size));
    }

    // 核销: 运营为主责, 管理员可代核销
    @PostMapping("/verify")
    @RequireRole({"OPERATOR", "ADMIN"})
    public Result<TicketCode> verify(@RequestBody Map<String, String> body) {
        return Result.ok(ticketService.verify(body.get("ticketCode")));
    }
}
