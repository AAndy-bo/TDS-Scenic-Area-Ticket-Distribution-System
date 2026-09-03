package com.huangxin.tds.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.common.Result;
import com.huangxin.tds.dto.StockAdjustReq;
import com.huangxin.tds.dto.StockPlanReq;
import com.huangxin.tds.dto.StockReleaseReq;
import com.huangxin.tds.dto.StockReserveReq;
import com.huangxin.tds.entity.StockDailySnapshot;
import com.huangxin.tds.entity.StockSyncLog;
import com.huangxin.tds.entity.TicketStock;
import com.huangxin.tds.mapper.StockDailySnapshotMapper;
import com.huangxin.tds.mapper.StockSyncLogMapper;
import com.huangxin.tds.mapper.TicketStockMapper;
import com.huangxin.tds.security.RequireRole;
import com.huangxin.tds.service.StockService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * 库存中心(规格书 4.3.2 / 6.3.4). 计划/调整/锁定/释放为 ADMIN/OPERATOR; 日历查询登录即可.
 */
@RestController
@RequestMapping("/api/stock")
@RequiredArgsConstructor
public class StockController {

    private final StockService stockService;
    private final TicketStockMapper stockMapper;
    private final StockSyncLogMapper syncLogMapper;
    private final StockDailySnapshotMapper snapshotMapper;

    @RequireRole({"ADMIN", "OPERATOR"})
    @PostMapping("/plan")
    public Result<Void> plan(@RequestBody StockPlanReq req) {
        stockService.generatePlan(req);
        return Result.ok();
    }

    @RequireRole({"ADMIN", "OPERATOR"})
    @PutMapping("/adjust")
    public Result<Void> adjust(@RequestBody StockAdjustReq req) {
        stockService.adjust(req);
        return Result.ok();
    }

    @RequireRole({"ADMIN", "OPERATOR"})
    @PostMapping("/reserve")
    public Result<Void> reserve(@RequestBody StockReserveReq req) {
        stockService.reserve(req);
        return Result.ok();
    }

    @RequireRole({"ADMIN", "OPERATOR"})
    @PostMapping("/release")
    public Result<Void> release(@RequestBody StockReleaseReq req) {
        stockService.release(req);
        return Result.ok();
    }

    /** 日历库存(某月每日 total/locked/sold), 可售=total-locked-sold 由前端计算 */
    @GetMapping("/calendar")
    public Result<List<TicketStock>> calendar(@RequestParam Long productId, @RequestParam String month) {
        YearMonth ym = YearMonth.parse(month);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();
        List<TicketStock> list = stockMapper.selectList(Wrappers.<TicketStock>lambdaQuery()
                .eq(TicketStock::getProductId, productId)
                .between(TicketStock::getTravelDate, start, end)
                .orderByAsc(TicketStock::getTravelDate));
        return Result.ok(list);
    }

    @RequireRole({"ADMIN", "OPERATOR"})
    @GetMapping("/log/page")
    public Result<PageResult<StockSyncLog>> logPage(@RequestParam(required = false) Long productId,
                                                    @RequestParam(required = false) String travelDate,
                                                    @RequestParam(required = false) Integer type,
                                                    @RequestParam(defaultValue = "1") long page,
                                                    @RequestParam(defaultValue = "10") long size) {
        // 注意: eq(cond, ...) 的第三个参数会被提前求值, 必须先判空串再 parse
        LocalDate td = StringUtils.hasText(travelDate) ? LocalDate.parse(travelDate) : null;
        var q = Wrappers.<StockSyncLog>lambdaQuery()
                .eq(productId != null, StockSyncLog::getProductId, productId)
                .eq(td != null, StockSyncLog::getTravelDate, td)
                .eq(type != null, StockSyncLog::getChangeType, type)
                .orderByDesc(StockSyncLog::getId);
        var pg = syncLogMapper.selectPage(new Page<>(page, size), q);
        return Result.ok(new PageResult<>(pg.getTotal(), pg.getRecords()));
    }

    @RequireRole({"ADMIN", "OPERATOR"})
    @GetMapping("/snapshot/page")
    public Result<PageResult<StockDailySnapshot>> snapshotPage(@RequestParam(required = false) Long productId,
                                                               @RequestParam(required = false) String date,
                                                               @RequestParam(defaultValue = "1") long page,
                                                               @RequestParam(defaultValue = "10") long size) {
        LocalDate d = StringUtils.hasText(date) ? LocalDate.parse(date) : null;
        var q = Wrappers.<StockDailySnapshot>lambdaQuery()
                .eq(productId != null, StockDailySnapshot::getProductId, productId)
                .eq(d != null, StockDailySnapshot::getSnapshotDate, d)
                .orderByDesc(StockDailySnapshot::getSnapshotDate, StockDailySnapshot::getProductId);
        var pg = snapshotMapper.selectPage(new Page<>(page, size), q);
        return Result.ok(new PageResult<>(pg.getTotal(), pg.getRecords()));
    }
}
