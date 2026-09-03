package com.huangxin.tds.controller;

import com.huangxin.tds.common.Result;
import com.huangxin.tds.job.OrderTimeoutJob;
import com.huangxin.tds.job.SettleBillJob;
import com.huangxin.tds.job.StockSnapshotJob;
import com.huangxin.tds.security.RequireRole;
import com.huangxin.tds.service.SettleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * 运维/验收用手动触发接口(ADMIN). 用于在不等 cron 时刻的情况下立即跑定时任务做验收.
 */
@RestController
@RequestMapping("/api/dev")
@RequiredArgsConstructor
@RequireRole("ADMIN")
public class DevController {

    private final StockSnapshotJob snapshotJob;
    private final OrderTimeoutJob timeoutJob;
    private final SettleBillJob settleJob;
    private final SettleService settleService;

    @PostMapping("/snapshot")
    public Result<Void> runSnapshot() {
        snapshotJob.doRun();
        return Result.ok();
    }

    @PostMapping("/order-timeout")
    public Result<Void> runOrderTimeout() {
        timeoutJob.doRun();
        return Result.ok();
    }

    @PostMapping("/settle")
    public Result<Void> runSettle(@RequestParam(required = false) String date) {
        LocalDate d = (date != null && !date.isBlank())
                ? LocalDate.parse(date)
                : LocalDate.now().minusDays(1);
        settleService.generateForDate(d);
        return Result.ok();
    }
}
