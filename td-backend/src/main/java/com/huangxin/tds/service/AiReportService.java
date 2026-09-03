package com.huangxin.tds.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huangxin.tds.ai.AiGateway;
import com.huangxin.tds.common.BizException;
import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.entity.AiAnalysisReport;
import com.huangxin.tds.mapper.AiAnalysisReportMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 销售分析报告服务(规格书 6.3.8 / 模块 08 A3).
 *
 * <p>LLM 不直连数据库: 统计数字由 ReportService 在 Java 侧聚合后以 JSON 传入 AI 微服务,
 * 服务返回 Markdown 报告. 生成过程异步(提交到 bizExecutor), 前端用 taskId 轮询状态.
 *
 * <p>报告状态: 0 生成中 / 1 已完成 / 2 生成失败.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiReportService {

    private static final int STATUS_GEN = 0;
    private static final int STATUS_DONE = 1;
    private static final int STATUS_FAIL = 2;

    private final AiAnalysisReportMapper reportMapper;
    private final ReportService reportService;
    private final AiGateway aiGateway;
    private final org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor bizExecutor;
    private final ObjectMapper objectMapper;

    /** 生成分析报告(返回 taskId, 异步填充) */
    public Long generate(String startDate, String endDate, String dimension, Long userId) {
        AiAnalysisReport r = new AiAnalysisReport();
        r.setUserId(userId);
        r.setTitle((dimension == null ? "date" : dimension) + " 销售分析 " + startDate + "~" + endDate);
        r.setStatRangeStart(parse(startDate));
        r.setStatRangeEnd(parse(endDate));
        r.setDimension(dimension == null ? "date" : dimension);
        r.setStatus(STATUS_GEN);
        r.setCreateTime(LocalDateTime.now());
        r.setUpdateTime(LocalDateTime.now());
        reportMapper.insert(r);
        Long id = r.getId();
        // 异步生成, 不阻塞 Tomcat 线程(规格书 6.4.4)
        bizExecutor.submit(() -> runGenerate(id, startDate, endDate, r.getDimension()));
        return id;
    }

    private void runGenerate(Long id, String start, String end, String dimension) {
        try {
            Map<String, Object> stat = buildStat(start, end, dimension);
            @SuppressWarnings("unchecked")
            Map<String, Object> resp = aiGateway.post("/analysis/report",
                    Map.of("statJson", stat,
                            "rangeStart", start == null ? "" : start,
                            "rangeEnd", end == null ? "" : end,
                            "dimension", dimension),
                    Map.class);
            String md = String.valueOf(resp.getOrDefault("reportMarkdown", ""));
            int cost = resp.get("costMs") == null ? 0 : ((Number) resp.get("costMs")).intValue();
            AiAnalysisReport upd = new AiAnalysisReport();
            upd.setId(id);
            upd.setReportText(md);
            upd.setStatData(objectMapper.writeValueAsString(stat));
            upd.setCostMs(cost);
            upd.setStatus(STATUS_DONE);
            upd.setUpdateTime(LocalDateTime.now());
            reportMapper.updateById(upd);
        } catch (BizException e) {
            // AI 不可用 -> 兜底文案, 仍置为已完成(避免前端一直轮询"生成中")
            AiAnalysisReport upd = new AiAnalysisReport();
            upd.setId(id);
            upd.setReportText("AI 服务暂不可用，请稍后再试；统计快照已保存，可在稍后重试生成。");
            upd.setStatus(STATUS_DONE);
            upd.setUpdateTime(LocalDateTime.now());
            reportMapper.updateById(upd);
        } catch (Exception e) {
            log.error("report generate failed id={}", id, e);
            AiAnalysisReport upd = new AiAnalysisReport();
            upd.setId(id);
            upd.setStatus(STATUS_FAIL);
            // AiAnalysisReport 无 failReason 字段, 错误信息落入 reportText 以便前端展示
            upd.setReportText("报告生成失败：" + e.getMessage());
            upd.setUpdateTime(LocalDateTime.now());
            reportMapper.updateById(upd);
        }
    }

    /** 聚合统计快照(与 M4 报表口径一致, admin 视角) */
    private Map<String, Object> buildStat(String start, String end, String dim) {
        Map<String, Object> stat = new LinkedHashMap<>();
        stat.put("rangeStart", start);
        stat.put("rangeEnd", end);
        stat.put("dimension", dim);
        stat.put("dashboard", reportService.dashboard());
        String g = "month".equals(dim) ? "month" : "week".equals(dim) ? "week" : "day";
        stat.put("salesTrend", reportService.salesTrend(start, end, g, null, null));
        stat.put("productRank", reportService.productRank(start, end, "10", null));
        stat.put("channelShare", reportService.channelShare(start, end));
        stat.put("verifyRate", reportService.verifyRate(start, end, null));
        return stat;
    }

    public AiAnalysisReport detail(Long id) {
        return reportMapper.selectById(id);
    }

    public PageResult<AiAnalysisReport> page(long page, long size) {
        Page<AiAnalysisReport> pg = new Page<>(page, size);
        QueryWrapper<AiAnalysisReport> qw = new QueryWrapper<>();
        qw.orderByDesc("create_time");
        reportMapper.selectPage(pg, qw);
        return new PageResult<>(pg.getTotal(), pg.getRecords());
    }

    private LocalDate parse(String s) {
        return (s == null || s.isBlank()) ? null : LocalDate.parse(s.trim());
    }
}
