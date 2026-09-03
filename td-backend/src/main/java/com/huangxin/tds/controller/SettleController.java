package com.huangxin.tds.controller;

import com.huangxin.tds.common.Result;
import com.huangxin.tds.dto.SettleAdjustReq;
import com.huangxin.tds.dto.SettlePaymentReq;
import com.huangxin.tds.security.RequireRole;
import com.huangxin.tds.service.SettleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 结算对账接口(规格书 6.3.6). 结算单分页/详情(数据权限); 渠道确认; OPERATOR 调整/回款.
 */
@RestController
@RequestMapping("/api/settle")
@RequiredArgsConstructor
public class SettleController {

    private final SettleService settleService;

    @GetMapping("/bill/page")
    public Result<?> page(@RequestParam(required = false) Long channelId,
                          @RequestParam(required = false) Integer status,
                          @RequestParam long page,
                          @RequestParam long size) {
        return Result.ok(settleService.page(channelId, status, page, size));
    }

    @GetMapping("/bill/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(settleService.detail(id));
    }

    @PutMapping("/bill/{id}/confirm")
    @RequireRole("CHANNEL")
    public Result<Void> confirm(@PathVariable Long id) {
        settleService.confirm(id);
        return Result.ok();
    }

    // 金额调整: 运营为主责, 管理员可代操作
    @PostMapping("/bill/{id}/adjust")
    @RequireRole({"OPERATOR", "ADMIN"})
    public Result<Void> adjust(@PathVariable Long id, @RequestBody SettleAdjustReq req) {
        settleService.adjust(id, req.getAmount(), req.getRemark());
        return Result.ok();
    }

    // 回款登记: 运营为主责, 管理员可代登记
    @PostMapping("/payment")
    @RequireRole({"OPERATOR", "ADMIN"})
    public Result<Void> payment(@RequestBody SettlePaymentReq req) {
        settleService.payment(req.getBillId(), req.getAmount(), req.getPayWay(), req.getPayNo());
        return Result.ok();
    }

    @GetMapping("/payment/page")
    @RequireRole({"OPERATOR", "ADMIN"})
    public Result<?> paymentPage(@RequestParam Long billId,
                                 @RequestParam long page,
                                 @RequestParam long size) {
        return Result.ok(settleService.paymentPage(billId, page, size));
    }
}
