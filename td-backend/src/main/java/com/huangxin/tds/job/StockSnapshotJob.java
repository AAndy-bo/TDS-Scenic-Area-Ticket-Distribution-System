package com.huangxin.tds.job;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.huangxin.tds.entity.StockDailySnapshot;
import com.huangxin.tds.entity.SysJobLog;
import com.huangxin.tds.entity.TicketStock;
import com.huangxin.tds.mapper.StockDailySnapshotMapper;
import com.huangxin.tds.mapper.SysJobLogMapper;
import com.huangxin.tds.mapper.TicketStockMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 库存每日快照任务(规格书 4.3.2): 每日 23:55 按产品汇总当日 计划/锁定/已售/剩余,
 * 与上一日快照核对差异写入 diff 字段, 记 sys_job_log.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StockSnapshotJob {

    private final TicketStockMapper stockMapper;
    private final StockDailySnapshotMapper snapshotMapper;
    private final SysJobLogMapper jobLogMapper;

    @Scheduled(cron = "0 55 23 * * ?")
    public void run() {
        doRun();
    }

    public void doRun() {
        LocalDate today = LocalDate.now();
        long start = System.currentTimeMillis();
        List<TicketStock> all = stockMapper.selectList(null);
        // 按产品聚合
        Map<Long, int[]> agg = new HashMap<>();
        for (TicketStock s : all) {
            int[] a = agg.computeIfAbsent(s.getProductId(), k -> new int[3]);
            a[0] += s.getTotalQty();
            a[1] += s.getLockedQty();
            a[2] += s.getSoldQty();
        }
        int count = 0;
        for (Map.Entry<Long, int[]> e : agg.entrySet()) {
            Long pid = e.getKey();
            int[] a = e.getValue();
            int total = a[0], locked = a[1], sold = a[2], avail = total - locked - sold;
            StockDailySnapshot prev = snapshotMapper.selectOne(Wrappers.<StockDailySnapshot>lambdaQuery()
                    .eq(StockDailySnapshot::getProductId, pid)
                    .lt(StockDailySnapshot::getSnapshotDate, today)
                    .orderByDesc(StockDailySnapshot::getSnapshotDate)
                    .last("limit 1"));
            StockDailySnapshot snap = new StockDailySnapshot();
            snap.setProductId(pid);
            snap.setSnapshotDate(today);
            snap.setTotalQty(total);
            snap.setLockedQty(locked);
            snap.setSoldQty(sold);
            snap.setAvailableQty(avail);
            if (prev != null) {
                snap.setDiffTotal(total - prev.getTotalQty());
                snap.setDiffSold(sold - prev.getSoldQty());
                snap.setDiffAvailable(avail - prev.getAvailableQty());
            } else {
                snap.setDiffTotal(total);
                snap.setDiffSold(sold);
                snap.setDiffAvailable(avail);
            }
            snapshotMapper.insert(snap);
            count++;
        }
        SysJobLog jl = new SysJobLog();
        jl.setJobName("stockSnapshot");
        jl.setBizDate(today);
        jl.setStatus(count == 0 ? 3 : 1);
        jl.setDetail("快照产品数=" + count);
        jl.setCostMs((int) (System.currentTimeMillis() - start));
        jobLogMapper.insert(jl);
        log.info("StockSnapshotJob 完成, 快照产品数={}", count);
    }
}
