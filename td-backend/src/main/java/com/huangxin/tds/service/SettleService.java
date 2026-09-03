package com.huangxin.tds.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huangxin.tds.common.BizException;
import com.huangxin.tds.common.ErrorCode;
import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.entity.Channel;
import com.huangxin.tds.entity.DistributionOrder;
import com.huangxin.tds.entity.PaymentRecord;
import com.huangxin.tds.entity.SettlementBill;
import com.huangxin.tds.entity.SettlementDetail;
import com.huangxin.tds.mapper.ChannelMapper;
import com.huangxin.tds.mapper.DistributionOrderMapper;
import com.huangxin.tds.mapper.PaymentRecordMapper;
import com.huangxin.tds.mapper.SettlementBillMapper;
import com.huangxin.tds.mapper.SettlementDetailMapper;
import com.huangxin.tds.security.AuthContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 结算对账服务(规格书 4.3.5 / 模块 07).
 * T+1 按渠道汇总前一日已支付订单 + 退款 -> 生成结算单 + 明细(对账差异标记); 渠道确认后锁定; 回款累计=应结自动结清; 超额拒绝.
 */
@Service
@RequiredArgsConstructor
public class SettleService {

    private final SettlementBillMapper billMapper;
    private final SettlementDetailMapper detailMapper;
    private final DistributionOrderMapper orderMapper;
    private final PaymentRecordMapper paymentMapper;
    private final ChannelMapper channelMapper;

    /** 为指定业务日生成结算单(供定时任务与手动触发共用). bizDate 通常为昨日. */
    @Transactional
    public void generateForDate(LocalDate bizDate) {
        LocalDateTime start = bizDate.atStartOfDay();
        LocalDateTime end = bizDate.plusDays(1).atStartOfDay();
        List<Channel> channels = channelMapper.selectList(Wrappers.<Channel>lambdaQuery().eq(Channel::getStatus, 1));
        for (Channel ch : channels) {
            List<DistributionOrder> paid = orderMapper.selectList(Wrappers.<DistributionOrder>lambdaQuery()
                    .eq(DistributionOrder::getChannelId, ch.getId())
                    .between(DistributionOrder::getPayTime, start, end)
                    .in(DistributionOrder::getStatus, 1, 2, 3));
            List<DistributionOrder> refunded = orderMapper.selectList(Wrappers.<DistributionOrder>lambdaQuery()
                    .eq(DistributionOrder::getChannelId, ch.getId())
                    .between(DistributionOrder::getRefundAuditTime, start, end)
                    .eq(DistributionOrder::getStatus, 6));
            if (paid.isEmpty() && refunded.isEmpty()) continue;

            // 幂等: 同渠道同账期唯一(uk_channel_period)
            if (billMapper.selectCount(Wrappers.<SettlementBill>lambdaQuery()
                    .eq(SettlementBill::getChannelId, ch.getId())
                    .eq(SettlementBill::getPeriodStart, bizDate)
                    .eq(SettlementBill::getPeriodEnd, bizDate)) > 0) continue;

            BigDecimal sales = paid.stream().map(DistributionOrder::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal refund = refunded.stream().map(DistributionOrder::getRefundAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

            SettlementBill bill = new SettlementBill();
            bill.setBillNo("STL" + bizDate.format(DateTimeFormatter.BASIC_ISO_DATE)
                    + String.format("%03d", ch.getId() % 1000) + String.format("%03d", (int) (System.currentTimeMillis() % 1000)));
            bill.setChannelId(ch.getId());
            bill.setPeriodStart(bizDate);
            bill.setPeriodEnd(bizDate);
            bill.setSalesAmount(sales);
            bill.setRefundAmount(refund);
            bill.setAdjustAmount(BigDecimal.ZERO);
            bill.setPayableAmount(sales.subtract(refund));
            bill.setPaidAmount(BigDecimal.ZERO);
            bill.setStatus(0);
            billMapper.insert(bill);

            for (DistributionOrder o : paid) {
                SettlementDetail d = new SettlementDetail();
                d.setBillId(bill.getId());
                d.setDetailType(1);
                d.setOrderId(o.getId());
                d.setAmount(o.getTotalAmount());
                d.setDiffFlag(0);
                detailMapper.insert(d);
            }
            for (DistributionOrder o : refunded) {
                SettlementDetail d = new SettlementDetail();
                d.setBillId(bill.getId());
                d.setDetailType(2);
                d.setOrderId(o.getId());
                d.setAmount(o.getRefundAmount());
                d.setDiffFlag(0);
                detailMapper.insert(d);
            }
        }
    }

    /** 渠道商确认(锁定, 不可再增删明细) */
    public void confirm(Long billId) {
        SettlementBill b = billMapper.selectById(billId);
        if (b == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "结算单不存在");
        Long ch = AuthContext.getChannelId();
        if (ch != null && !ch.equals(b.getChannelId())) throw new BizException(ErrorCode.FORBIDDEN);
        if (b.getStatus() != 0) throw new BizException(ErrorCode.SETTLE_STATE_ERROR);
        b.setStatus(1);
        b.setConfirmTime(LocalDateTime.now());
        billMapper.updateById(b);
    }

    /** OPERATOR 添加调整明细(仅待确认状态可改) */
    @Transactional
    public void adjust(Long billId, BigDecimal amount, String remark) {
        SettlementBill b = billMapper.selectById(billId);
        if (b == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "结算单不存在");
        if (b.getStatus() != 0) throw new BizException(ErrorCode.SETTLE_STATE_ERROR);
        SettlementDetail d = new SettlementDetail();
        d.setBillId(billId);
        d.setDetailType(3);
        d.setAmount(amount);
        d.setRemark(remark);
        d.setDiffFlag(0);
        detailMapper.insert(d);
        b.setAdjustAmount(b.getAdjustAmount().add(amount));
        b.setPayableAmount(b.getSalesAmount().subtract(b.getRefundAmount()).add(b.getAdjustAmount()));
        billMapper.updateById(b);
    }

    /** OPERATOR 回款登记(累计=应结 -> 自动结清; 超额拒绝) */
    @Transactional
    public void payment(Long billId, BigDecimal amount, Integer payWay, String payNo) {
        SettlementBill b = billMapper.selectById(billId);
        if (b == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "结算单不存在");
        if (b.getStatus() == 3) throw new BizException(ErrorCode.SETTLE_STATE_ERROR);
        BigDecimal paid = b.getPaidAmount().add(amount);
        if (paid.compareTo(b.getPayableAmount()) > 0) throw new BizException(ErrorCode.SETTLE_OVERPAID);
        PaymentRecord pr = new PaymentRecord();
        pr.setBizType(3);
        pr.setBizNo(b.getBillNo());
        pr.setChannelId(b.getChannelId());
        pr.setAmount(amount);
        pr.setPayWay(payWay);
        pr.setPayNo(payNo);
        pr.setPayTime(LocalDateTime.now());
        paymentMapper.insert(pr);
        b.setPaidAmount(paid);
        b.setStatus(paid.compareTo(b.getPayableAmount()) >= 0 ? 3 : 2);
        billMapper.updateById(b);
    }

    public PageResult<SettlementBill> page(Long channelId, Integer status, long page, long size) {
        var q = Wrappers.<SettlementBill>lambdaQuery();
        Long ch = AuthContext.getChannelId();
        if (ch != null) q.eq(SettlementBill::getChannelId, ch);
        else if (channelId != null) q.eq(SettlementBill::getChannelId, channelId);
        q.eq(status != null, SettlementBill::getStatus, status);
        q.orderByDesc(SettlementBill::getId);
        IPage<SettlementBill> pg = billMapper.selectPage(new Page<>(page, size), q);
        return new PageResult<>(pg.getTotal(), pg.getRecords());
    }

    public Map<String, Object> detail(Long id) {
        SettlementBill b = billMapper.selectById(id);
        if (b == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "结算单不存在");
        Long ch = AuthContext.getChannelId();
        if (ch != null && !ch.equals(b.getChannelId())) throw new BizException(ErrorCode.FORBIDDEN);
        List<SettlementDetail> ds = detailMapper.selectList(Wrappers.<SettlementDetail>lambdaQuery().eq(SettlementDetail::getBillId, id));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("bill", b);
        m.put("details", ds);
        return m;
    }

    public PageResult<PaymentRecord> paymentPage(Long billId, long page, long size) {
        SettlementBill b = billMapper.selectById(billId);
        if (b == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "结算单不存在");
        Long ch = AuthContext.getChannelId();
        if (ch != null && !ch.equals(b.getChannelId())) throw new BizException(ErrorCode.FORBIDDEN);
        var q = Wrappers.<PaymentRecord>lambdaQuery()
                .eq(PaymentRecord::getBizType, 3).eq(PaymentRecord::getBizNo, b.getBillNo())
                .orderByDesc(PaymentRecord::getId);
        IPage<PaymentRecord> pg = paymentMapper.selectPage(new Page<>(page, size), q);
        return new PageResult<>(pg.getTotal(), pg.getRecords());
    }
}
