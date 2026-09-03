package com.huangxin.tds.job;

import com.huangxin.tds.entity.SysJobLog;
import com.huangxin.tds.mapper.SysJobLogMapper;
import com.huangxin.tds.service.SettleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * T+1 结算单生成任务(规格书 4.3.5 / T16): 每日 01:00 按渠道汇总前一日已支付订单 + 退款,
 * 生成结算单与明细(对账差异标记), 写 sys_job_log. 幂等(同渠道同账期唯一).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SettleBillJob {

    private final SettleService settleService;
    private final SysJobLogMapper jobLogMapper;

    @Scheduled(cron = "0 0 1 * * ?")
    public void run() {
        doRun();
    }

    public void doRun() {
        LocalDate bizDate = LocalDate.now().minusDays(1); // 昨日
        long start = System.currentTimeMillis();
        try {
            settleService.generateForDate(bizDate);
            SysJobLog jl = new SysJobLog();
            jl.setJobName("settleBill");
            jl.setBizDate(bizDate);
            jl.setStatus(1);
            jl.setDetail("生成结算单完成(账期=" + bizDate + ")");
            jl.setCostMs((int) (System.currentTimeMillis() - start));
            jobLogMapper.insert(jl);
            log.info("SettleBillJob 完成, 账期={}", bizDate);
        } catch (Exception e) {
            log.error("SettleBillJob 失败", e);
            SysJobLog jl = new SysJobLog();
            jl.setJobName("settleBill");
            jl.setBizDate(bizDate);
            jl.setStatus(2);
            jl.setDetail("失败: " + e.getMessage());
            jl.setCostMs((int) (System.currentTimeMillis() - start));
            jobLogMapper.insert(jl);
        }
    }
}
