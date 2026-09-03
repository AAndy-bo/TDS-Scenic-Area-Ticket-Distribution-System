package com.huangxin.tds.job;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.huangxin.tds.entity.DistributionOrder;
import com.huangxin.tds.entity.OrderItem;
import com.huangxin.tds.entity.SysJobLog;
import com.huangxin.tds.mapper.DistributionOrderMapper;
import com.huangxin.tds.mapper.OrderItemMapper;
import com.huangxin.tds.mapper.SysJobLogMapper;
import com.huangxin.tds.service.StockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 超时待支付订单取消任务(规格书 4.3.3 / T10): 每5分钟扫描超30分钟未支付订单,
 * 置为已取消(5)并释放锁定库存, 记 sys_job_log.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderTimeoutJob {

    private final DistributionOrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final StockService stockService;
    private final SysJobLogMapper jobLogMapper;

    /** 订单状态: 0待支付 4已取消(见 DistributionOrder 状态枚举) */
    private static final int ST_PENDING = 0, ST_CANCELLED = 4;

    @Scheduled(cron = "0 */5 * * * ?")
    public void run() {
        doRun();
    }

    public void doRun() {
        LocalDate today = LocalDate.now();
        long start = System.currentTimeMillis();
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(30);
        List<DistributionOrder> pending = orderMapper.selectList(Wrappers.<DistributionOrder>lambdaQuery()
                .eq(DistributionOrder::getStatus, ST_PENDING)
                .lt(DistributionOrder::getCreateTime, cutoff));
        int cancelled = 0;
        for (DistributionOrder o : pending) {
            List<OrderItem> items = orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                    .eq(OrderItem::getOrderId, o.getId()));
            o.setStatus(ST_CANCELLED);
            orderMapper.updateById(o);
            stockService.releaseByOrder(o.getOrderNo(), items);
            cancelled++;
        }
        SysJobLog jl = new SysJobLog();
        jl.setJobName("orderTimeout");
        jl.setBizDate(today);
        jl.setStatus(1);
        jl.setDetail("取消超时订单=" + cancelled);
        jl.setCostMs((int) (System.currentTimeMillis() - start));
        jobLogMapper.insert(jl);
        log.info("OrderTimeoutJob 完成, 取消超时订单={}", cancelled);
    }
}
