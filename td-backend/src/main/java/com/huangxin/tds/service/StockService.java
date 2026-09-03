package com.huangxin.tds.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.huangxin.tds.common.BizException;
import com.huangxin.tds.common.ErrorCode;
import com.huangxin.tds.dto.StockAdjustReq;
import com.huangxin.tds.dto.StockPlanReq;
import com.huangxin.tds.dto.StockReleaseReq;
import com.huangxin.tds.dto.StockReserveReq;
import com.huangxin.tds.entity.OrderItem;
import com.huangxin.tds.entity.StockSyncLog;
import com.huangxin.tds.entity.TicketStock;
import com.huangxin.tds.mapper.StockSyncLogMapper;
import com.huangxin.tds.mapper.TicketStockMapper;
import com.huangxin.tds.security.AuthContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/**
 * 库存中心(规格书 4.3.2). 防超卖核心: reserve 走乐观锁条件更新 + 重试1次.
 * 所有变更写 stock_sync_log(before/after 可售).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockService {

    private final TicketStockMapper stockMapper;
    private final StockSyncLogMapper syncLogMapper;

    /** change_type: 1下单锁定 2支付扣减 3取消释放 4退款释放 5手动调整 6计划生成 */
    private static final int T_LOCK = 1, T_DEDUCT = 2, T_RELEASE = 3, T_REFUND = 4, T_ADJUST = 5, T_PLAN = 6;

    private int available(TicketStock s) {
        return s.getTotalQty() - s.getLockedQty() - s.getSoldQty();
    }

    private Long operatorId() {
        return AuthContext.get() == null ? null : AuthContext.getUserId();
    }

    private void writeLog(Long productId, LocalDate travelDate, int type, int changeQty, int before, int after, String bizNo) {
        StockSyncLog l = new StockSyncLog();
        l.setProductId(productId);
        l.setTravelDate(travelDate);
        l.setChangeType(type);
        l.setChangeQty(changeQty);
        l.setBeforeQty(before);
        l.setAfterQty(after);
        l.setBizNo(bizNo);
        l.setOperatorId(operatorId());
        syncLogMapper.insert(l);
    }

    /** 批量生成未来 N 天每日库存计划 */
    public void generatePlan(StockPlanReq req) {
        if (req.getProductId() == null || req.getStartDate() == null || req.getEndDate() == null || req.getDailyQty() == null)
            throw new BizException(ErrorCode.UNKNOWN.getCode(), "参数不完整");
        if (req.getEndDate().isBefore(req.getStartDate()))
            throw new BizException(ErrorCode.UNKNOWN.getCode(), "结束日期不能早于开始日期");
        LocalDate d = req.getStartDate();
        while (!d.isAfter(req.getEndDate())) {
            TicketStock s = stockMapper.selectOne(Wrappers.<TicketStock>lambdaQuery()
                    .eq(TicketStock::getProductId, req.getProductId()).eq(TicketStock::getTravelDate, d));
            int before = (s == null) ? 0 : available(s);
            if (s == null) {
                s = new TicketStock();
                s.setProductId(req.getProductId());
                s.setTravelDate(d);
                s.setTotalQty(req.getDailyQty());
                s.setLockedQty(0);
                s.setSoldQty(0);
                stockMapper.insert(s);
            } else {
                // 调高/调低总量, 但不低于已锁定+已售
                int safeTotal = Math.max(req.getDailyQty(), s.getLockedQty() + s.getSoldQty());
                s.setTotalQty(safeTotal);
                stockMapper.updateById(s);
            }
            int after = available(s);
            writeLog(req.getProductId(), d, T_PLAN, req.getDailyQty(), before, after, "PLAN");
            d = d.plusDays(1);
        }
    }

    /** 手动调整某日总库存(不得低于已售) */
    public void adjust(StockAdjustReq req) {
        TicketStock s = stockMapper.selectOne(Wrappers.<TicketStock>lambdaQuery()
                .eq(TicketStock::getProductId, req.getProductId()).eq(TicketStock::getTravelDate, req.getTravelDate()));
        if (s == null) {
            s = new TicketStock();
            s.setProductId(req.getProductId());
            s.setTravelDate(req.getTravelDate());
            s.setTotalQty(req.getTotalQty());
            s.setLockedQty(0);
            s.setSoldQty(0);
            stockMapper.insert(s);
            writeLog(req.getProductId(), req.getTravelDate(), T_ADJUST, req.getTotalQty(), 0, req.getTotalQty(), "ADJUST");
            return;
        }
        int before = available(s);
        if (req.getTotalQty() < s.getSoldQty())
            throw new BizException(ErrorCode.UNKNOWN.getCode(), "总库存不得低于已售数量(" + s.getSoldQty() + ")");
        int oldTotal = s.getTotalQty();
        s.setTotalQty(req.getTotalQty());
        stockMapper.updateById(s);
        int after = available(s);
        writeLog(req.getProductId(), req.getTravelDate(), T_ADJUST, req.getTotalQty() - oldTotal, before, after, "ADJUST");
    }

    /** 锁定库存(下单占用) —— 防超卖核心: 乐观锁条件更新 + 重试1次 */
    public void reserve(StockReserveReq req) {
        Integer qty = req.getQty();
        if (qty == null || qty <= 0) throw new BizException(ErrorCode.UNKNOWN.getCode(), "数量须为正");
        for (int attempt = 0; attempt < 2; attempt++) {
            TicketStock s = stockMapper.selectOne(Wrappers.<TicketStock>lambdaQuery()
                    .eq(TicketStock::getProductId, req.getProductId()).eq(TicketStock::getTravelDate, req.getTravelDate()));
            if (s == null) throw new BizException(ErrorCode.STOCK_NOT_ENOUGH);
            int avail = available(s);
            if (avail < qty) throw new BizException(ErrorCode.STOCK_NOT_ENOUGH);
            int aff = stockMapper.reserveLock(s.getId(), qty, s.getVersion());
            if (aff == 1) {
                writeLog(req.getProductId(), req.getTravelDate(), T_LOCK, qty, avail, avail - qty, req.getBizNo());
                return;
            }
            // version 冲突, 进入重试(重新读取最新值)
        }
        throw new BizException(ErrorCode.STOCK_NOT_ENOUGH);
    }

    /** 释放锁定(取消/退款) */
    public void release(StockReleaseReq req) {
        int qty = req.getQty();
        TicketStock s = stockMapper.selectOne(Wrappers.<TicketStock>lambdaQuery()
                .eq(TicketStock::getProductId, req.getProductId()).eq(TicketStock::getTravelDate, req.getTravelDate()));
        if (s == null) return;
        int before = available(s);
        int aff = stockMapper.releaseLock(s.getId(), qty);
        if (aff == 1) writeLog(req.getProductId(), req.getTravelDate(), T_RELEASE, qty, before, before + qty, req.getBizNo());
    }

    /** 支付扣减(锁定转已售) */
    public void deduct(Long productId, LocalDate travelDate, int qty, String bizNo) {
        TicketStock s = stockMapper.selectOne(Wrappers.<TicketStock>lambdaQuery()
                .eq(TicketStock::getProductId, productId).eq(TicketStock::getTravelDate, travelDate));
        if (s == null) return;
        int before = available(s);
        int aff = stockMapper.deductStock(s.getId(), qty);
        if (aff == 1) writeLog(productId, travelDate, T_DEDUCT, qty, before, before + qty, bizNo);
    }

    /** 退款释放(已售转可售, change_type=4) */
    public void releaseSold(Long productId, LocalDate travelDate, int qty, String bizNo) {
        TicketStock s = stockMapper.selectOne(Wrappers.<TicketStock>lambdaQuery()
                .eq(TicketStock::getProductId, productId).eq(TicketStock::getTravelDate, travelDate));
        if (s == null) return;
        int before = available(s);
        int aff = stockMapper.releaseSold(s.getId(), qty);
        if (aff == 1) writeLog(productId, travelDate, T_REFUND, qty, before, before + qty, bizNo);
    }

    /** 超时取消时按订单释放锁定(供 OrderTimeoutJob 调用) */
    public void releaseByOrder(String orderNo, List<OrderItem> items) {
        if (items == null) return;
        for (OrderItem it : items) {
            TicketStock s = stockMapper.selectOne(Wrappers.<TicketStock>lambdaQuery()
                    .eq(TicketStock::getProductId, it.getProductId()).eq(TicketStock::getTravelDate, it.getTravelDate()));
            if (s == null) continue;
            int before = available(s);
            int aff = stockMapper.releaseLock(s.getId(), it.getQuantity());
            if (aff == 1) writeLog(it.getProductId(), it.getTravelDate(), T_RELEASE, it.getQuantity(), before, before + it.getQuantity(), orderNo);
        }
    }
}
