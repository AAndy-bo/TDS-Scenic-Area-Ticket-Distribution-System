package com.huangxin.tds.controller;

import com.huangxin.tds.common.Result;
import com.huangxin.tds.dto.OrderCreateReq;
import com.huangxin.tds.dto.RefundAuditReq;
import com.huangxin.tds.security.RequireRole;
import com.huangxin.tds.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 分销订单接口(规格书 6.3.5). 渠道商下单/支付/取消/退款; OPERATOR 退款审核; 全部角色可读(数据权限).
 */
@RestController
@RequestMapping("/api/order")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping("/create")
    @RequireRole("CHANNEL")
    public Result<Long> create(@RequestBody OrderCreateReq req) {
        return Result.ok(orderService.createOrder(req));
    }

    @PostMapping("/{id}/pay")
    @RequireRole("CHANNEL")
    public Result<List<String>> pay(@PathVariable Long id) {
        return Result.ok(orderService.pay(id));
    }

    @PutMapping("/{id}/cancel")
    @RequireRole("CHANNEL")
    public Result<Void> cancel(@PathVariable Long id) {
        orderService.cancel(id);
        return Result.ok();
    }

    @PostMapping("/{id}/refund")
    @RequireRole("CHANNEL")
    public Result<Void> refund(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        String reason = (body == null) ? null : body.get("reason");
        orderService.applyRefund(id, reason);
        return Result.ok();
    }

    @PutMapping("/{id}/refund/audit")
    // 退款审核: 运营为主责, 管理员可代审(与项目其他写接口一致)
    @RequireRole({"OPERATOR", "ADMIN"})
    public Result<Void> auditRefund(@PathVariable Long id, @RequestBody RefundAuditReq req) {
        orderService.auditRefund(id, req);
        return Result.ok();
    }

    @GetMapping("/page")
    public Result<?> page(@RequestParam(required = false) String orderNo,
                          @RequestParam(required = false) Integer status,
                          @RequestParam(required = false) String startDate,
                          @RequestParam(required = false) String endDate,
                          @RequestParam long page,
                          @RequestParam long size) {
        // 前端未选日期时会传空串, 不能直接 parse(会抛 DateTimeParseException)
        LocalDate sd = StringUtils.hasText(startDate) ? LocalDate.parse(startDate) : null;
        LocalDate ed = StringUtils.hasText(endDate) ? LocalDate.parse(endDate) : null;
        return Result.ok(orderService.page(orderNo, status, sd, ed, page, size));
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(orderService.getDetail(id));
    }
}
