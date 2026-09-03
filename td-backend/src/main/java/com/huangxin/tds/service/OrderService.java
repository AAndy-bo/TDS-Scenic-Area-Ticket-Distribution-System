package com.huangxin.tds.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huangxin.tds.common.BizException;
import com.huangxin.tds.common.ErrorCode;
import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.dto.OrderCreateReq;
import com.huangxin.tds.dto.RefundAuditReq;
import com.huangxin.tds.dto.StockReleaseReq;
import com.huangxin.tds.dto.StockReserveReq;
import com.huangxin.tds.entity.Channel;
import com.huangxin.tds.entity.DistributionOrder;
import com.huangxin.tds.entity.OrderItem;
import com.huangxin.tds.entity.PaymentRecord;
import com.huangxin.tds.entity.ProductChannelPrice;
import com.huangxin.tds.entity.TicketCode;
import com.huangxin.tds.entity.TicketProduct;
import com.huangxin.tds.manager.TicketCodeManager;
import com.huangxin.tds.mapper.DistributionOrderMapper;
import com.huangxin.tds.mapper.OrderItemMapper;
import com.huangxin.tds.mapper.PaymentRecordMapper;
import com.huangxin.tds.mapper.ProductChannelPriceMapper;
import com.huangxin.tds.mapper.ChannelMapper;
import com.huangxin.tds.mapper.TicketCodeMapper;
import com.huangxin.tds.mapper.TicketProductMapper;
import com.huangxin.tds.security.AuthContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 分销订单服务(规格书 4.3.3 / 模块 05). 完整生命周期: 下单锁库存 -> 模拟支付出票 -> 取消释放 -> 退款审核作废释放.
 * 数据权限: CHANNEL 角色强制 channel_id = 当前渠道; 访问他人订单 -> FORBIDDEN.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final DistributionOrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final TicketCodeMapper ticketCodeMapper;
    private final TicketProductMapper productMapper;
    private final ChannelMapper channelMapper;
    private final ProductChannelPriceMapper priceMapper;
    private final PaymentRecordMapper paymentMapper;
    private final StockService stockService;
    private final TicketCodeManager ticketCodeManager;

    // ===== 查询 =====

    public PageResult<DistributionOrder> page(String orderNo, Integer status,
                                              LocalDate startDate, LocalDate endDate,
                                              long page, long size) {
        var q = Wrappers.<DistributionOrder>lambdaQuery()
                .like(StringUtils.hasText(orderNo), DistributionOrder::getOrderNo, orderNo)
                .eq(status != null, DistributionOrder::getStatus, status)
                .ge(startDate != null, DistributionOrder::getCreateTime, startDate == null ? null : startDate.atStartOfDay())
                .le(endDate != null, DistributionOrder::getCreateTime, endDate == null ? null : endDate.plusDays(1).atStartOfDay());
        Long channelId = AuthContext.getChannelId();
        if (channelId != null) q.eq(DistributionOrder::getChannelId, channelId);
        q.orderByDesc(DistributionOrder::getId);
        IPage<DistributionOrder> pg = orderMapper.selectPage(new Page<>(page, size), q);
        return new PageResult<>(pg.getTotal(), pg.getRecords());
    }

    public Map<String, Object> getDetail(Long id) {
        DistributionOrder o = orderMapper.selectById(id);
        if (o == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "订单不存在");
        Long ch = AuthContext.getChannelId();
        if (ch != null && !ch.equals(o.getChannelId())) throw new BizException(ErrorCode.FORBIDDEN);
        List<OrderItem> items = orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, id));
        List<TicketCode> tickets = ticketCodeMapper.selectList(Wrappers.<TicketCode>lambdaQuery().eq(TicketCode::getOrderId, id));
        List<PaymentRecord> pays = paymentMapper.selectList(Wrappers.<PaymentRecord>lambdaQuery()
                .eq(PaymentRecord::getBizNo, o.getOrderNo()));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("order", o);
        m.put("items", items);
        m.put("tickets", tickets);
        m.put("payments", pays);
        return m;
    }

    // ===== 下单 =====

    @Transactional
    public Long createOrder(OrderCreateReq req) {
        Long channelId = AuthContext.getChannelId();
        if (channelId == null) throw new BizException(ErrorCode.FORBIDDEN);
        Channel ch = channelMapper.selectById(channelId);
        if (ch == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "渠道不存在");
        if (ch.getStatus() == 3) throw new BizException(ErrorCode.CHANNEL_FROZEN);
        if (ch.getStatus() != 1) throw new BizException(ErrorCode.UNKNOWN.getCode(), "渠道未审核通过, 不可下单");
        if (req.getItems() == null || req.getItems().isEmpty())
            throw new BizException(ErrorCode.UNKNOWN.getCode(), "订单明细为空");

        LocalDate today = LocalDate.now();
        // 1) 校验 + 组装明细(暂不落库/不锁库存)
        List<OrderItem> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (OrderCreateReq.Item it : req.getItems()) {
            if (it.getQuantity() == null || it.getQuantity() <= 0)
                throw new BizException(ErrorCode.UNKNOWN.getCode(), "数量须为正");
            TicketProduct p = productMapper.selectById(it.getProductId());
            if (p == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "产品不存在");
            if (p.getStatus() != 1) throw new BizException(ErrorCode.PRODUCT_OFF_SHELF);
            if (it.getTravelDate() == null || it.getTravelDate().isBefore(today))
                throw new BizException(ErrorCode.DATE_INVALID);
            ProductChannelPrice price = priceMapper.selectOne(Wrappers.<ProductChannelPrice>lambdaQuery()
                    .eq(ProductChannelPrice::getProductId, p.getId())
                    .eq(ProductChannelPrice::getChannelId, channelId)
                    .eq(ProductChannelPrice::getStatus, 1)
                    .le(ProductChannelPrice::getStartDate, it.getTravelDate())
                    .ge(ProductChannelPrice::getEndDate, it.getTravelDate())
                    .last("LIMIT 1"));
            if (price == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "无有效渠道分销价, 无法下单");

            OrderItem oi = new OrderItem();
            oi.setProductId(p.getId());
            oi.setProductName(p.getProductName());
            oi.setTravelDate(it.getTravelDate());
            oi.setQuantity(it.getQuantity());
            oi.setUnitPrice(price.getPrice());
            oi.setSubtotal(price.getPrice().multiply(BigDecimal.valueOf(it.getQuantity())));
            oi.setRefundedQty(0);
            items.add(oi);
            total = total.add(oi.getSubtotal());
        }

        // 2) 落订单主表, 生成订单号(order_no 非空, 先占位再更新为真实单号)
        DistributionOrder o = new DistributionOrder();
        o.setChannelId(channelId);
        o.setTotalAmount(total);
        o.setRefundAmount(BigDecimal.ZERO);
        o.setStatus(0);
        o.setOrderNo("TMP" + System.nanoTime()); // 占位, 满足非空唯一约束
        orderMapper.insert(o);
        String orderNo = "TDS" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                + String.format("%06d", o.getId() % 1000000);
        o.setOrderNo(orderNo);
        orderMapper.updateById(o);

        // 3) 逐明细锁库存(乐观锁 + 重试) + 落明细. 任一失败 -> 事务回滚(含订单主表).
        for (OrderItem oi : items) {
            StockReserveReq rr = new StockReserveReq();
            rr.setProductId(oi.getProductId());
            rr.setTravelDate(oi.getTravelDate());
            rr.setQty(oi.getQuantity());
            rr.setBizNo(orderNo);
            stockService.reserve(rr);

            oi.setOrderId(o.getId());
            orderItemMapper.insert(oi);
        }
        return o.getId();
    }

    // ===== 模拟支付(幂等 -> 扣库存 -> 出票) =====

    @Transactional
    public List<String> pay(Long orderId) {
        DistributionOrder o = orderMapper.selectById(orderId);
        if (o == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "订单不存在");
        checkOwn(o);
        if (o.getStatus() != 0) return List.of(); // 幂等: 非待支付直接成功, 不重复扣减/出票

        List<OrderItem> items = orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, orderId));
        for (OrderItem it : items) {
            stockService.deduct(it.getProductId(), it.getTravelDate(), it.getQuantity(), o.getOrderNo());
        }
        PaymentRecord pr = new PaymentRecord();
        pr.setBizType(1);
        pr.setBizNo(o.getOrderNo());
        pr.setChannelId(o.getChannelId());
        pr.setAmount(o.getTotalAmount());
        pr.setPayWay(1);
        pr.setPayNo("PAY" + System.currentTimeMillis() + orderId);
        pr.setPayTime(LocalDateTime.now());
        paymentMapper.insert(pr);

        List<String> codes = new ArrayList<>();
        for (OrderItem it : items) {
            for (int i = 0; i < it.getQuantity(); i++) {
                String code = uniqueTicketCode();
                TicketCode tc = new TicketCode();
                tc.setTicketCode(code);
                tc.setOrderId(orderId);
                tc.setOrderItemId(it.getId());
                tc.setChannelId(o.getChannelId());
                tc.setProductId(it.getProductId());
                tc.setTravelDate(it.getTravelDate());
                tc.setStatus(0);
                ticketCodeMapper.insert(tc);
                codes.add(code);
            }
        }
        o.setStatus(1);
        o.setPayTime(LocalDateTime.now());
        orderMapper.updateById(o);
        return codes;
    }

    // ===== 取消(释放锁定库存) =====

    @Transactional
    public void cancel(Long orderId) {
        DistributionOrder o = orderMapper.selectById(orderId);
        if (o == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "订单不存在");
        checkOwn(o);
        if (o.getStatus() != 0) throw new BizException(ErrorCode.ORDER_STATE_ERROR);
        List<OrderItem> items = orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, orderId));
        for (OrderItem it : items) {
            StockReleaseReq rr = new StockReleaseReq();
            rr.setProductId(it.getProductId());
            rr.setTravelDate(it.getTravelDate());
            rr.setQty(it.getQuantity());
            rr.setBizNo(o.getOrderNo());
            stockService.release(rr);
        }
        o.setStatus(4);
        o.setCancelTime(LocalDateTime.now());
        orderMapper.updateById(o);
    }

    // ===== 申请退款(已核销票不可退) =====

    @Transactional
    public void applyRefund(Long orderId, String reason) {
        DistributionOrder o = orderMapper.selectById(orderId);
        if (o == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "订单不存在");
        checkOwn(o);
        if (o.getStatus() != 1 && o.getStatus() != 2 && o.getStatus() != 3)
            throw new BizException(ErrorCode.ORDER_STATE_ERROR);
        long verified = ticketCodeMapper.selectCount(Wrappers.<TicketCode>lambdaQuery()
                .eq(TicketCode::getOrderId, orderId).eq(TicketCode::getStatus, 1));
        if (verified > 0) throw new BizException(ErrorCode.REFUND_NOT_ALLOWED);
        o.setStatus(5);
        o.setRefundReason(reason);
        o.setRefundApplyTime(LocalDateTime.now());
        orderMapper.updateById(o);
    }

    // ===== 退款审核(OPERATOR) =====

    @Transactional
    public void auditRefund(Long orderId, RefundAuditReq req) {
        DistributionOrder o = orderMapper.selectById(orderId);
        if (o == null) throw new BizException(ErrorCode.UNKNOWN.getCode(), "订单不存在");
        if (o.getStatus() != 5) throw new BizException(ErrorCode.ORDER_STATE_ERROR);
        if (Boolean.TRUE.equals(req.getApproved())) {
            // 作废未使用票码
            List<TicketCode> tcs = ticketCodeMapper.selectList(Wrappers.<TicketCode>lambdaQuery()
                    .eq(TicketCode::getOrderId, orderId).eq(TicketCode::getStatus, 0));
            for (TicketCode tc : tcs) {
                tc.setStatus(2);
                ticketCodeMapper.updateById(tc);
            }
            // 释放已售库存(change_type=4)
            List<OrderItem> items = orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, orderId));
            for (OrderItem it : items) {
                stockService.releaseSold(it.getProductId(), it.getTravelDate(), it.getQuantity(), o.getOrderNo());
            }
            PaymentRecord pr = new PaymentRecord();
            pr.setBizType(2);
            pr.setBizNo(o.getOrderNo());
            pr.setChannelId(o.getChannelId());
            pr.setAmount(o.getTotalAmount());
            pr.setPayWay(2);
            pr.setPayNo("REF" + System.currentTimeMillis() + orderId);
            pr.setPayTime(LocalDateTime.now());
            pr.setRemark("订单退款");
            paymentMapper.insert(pr);

            o.setRefundAmount(o.getTotalAmount());
            o.setStatus(6);
            o.setRefundAuditTime(LocalDateTime.now());
            o.setRefundAuditorId(AuthContext.getUserId());
            o.setRefundAuditRemark(req.getReason());
            orderMapper.updateById(o);
        } else {
            o.setStatus(1);
            o.setRefundAuditTime(LocalDateTime.now());
            o.setRefundAuditRemark(req.getReason());
            orderMapper.updateById(o);
        }
    }

    // ===== 工具 =====

    private void checkOwn(DistributionOrder o) {
        Long ch = AuthContext.getChannelId();
        if (ch != null && !ch.equals(o.getChannelId())) throw new BizException(ErrorCode.FORBIDDEN);
    }

    private String uniqueTicketCode() {
        for (int i = 0; i < 20; i++) {
            String c = ticketCodeManager.generate();
            if (ticketCodeMapper.selectCount(Wrappers.<TicketCode>lambdaQuery().eq(TicketCode::getTicketCode, c)) == 0)
                return c;
        }
        throw new BizException(ErrorCode.UNKNOWN.getCode(), "票码生成失败");
    }
}
