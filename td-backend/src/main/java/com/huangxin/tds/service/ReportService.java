package com.huangxin.tds.service;

import com.huangxin.tds.mapper.ReportMapper;
import com.huangxin.tds.security.AuthContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 报表看板服务(规格书 4.4 / 模块 08).
 *
 * <p>设计约束:
 * <ul>
 *   <li>数据口径集中在本类与 ReportMapper, 前端只做展示, 保证与 AI 分析口径一致</li>
 *   <li>只统计 status &gt;= 1(已支付及之后)的订单, 待支付/已取消不计入</li>
 *   <li>CHANNEL 角色通过 AuthContext 强制注入 channelId, 只能看自己的数据</li>
 *   <li>日期参数一律允许空串(前端列表页会传空值), 空则走默认区间</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {

    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    /** CSV 单次导出上限, 防止大区间拖垮内存 */
    private static final int CSV_MAX_ROWS = 50000;

    private final ReportMapper reportMapper;

    // ------------------------------------------------------------------ 公共工具

    /** 空串/空白一律视为 null, 避免 LocalDate.parse("") 抛异常(前端会传空值参数) */
    private LocalDate parseDate(String s) {
        return StringUtils.hasText(s) ? LocalDate.parse(s.trim()) : null;
    }

    private Long parseLong(String s) {
        return StringUtils.hasText(s) ? Long.valueOf(s.trim()) : null;
    }

    private Integer parseInt(String s) {
        return StringUtils.hasText(s) ? Integer.valueOf(s.trim()) : null;
    }

    /**
     * 解析查询区间: 缺省近 30 天(含今天); 返回 [from 00:00, to+1天 00:00) 左闭右开.
     */
    private LocalDateTime[] range(String startDate, String endDate) {
        LocalDate today = LocalDate.now();
        LocalDate from = parseDate(startDate);
        LocalDate to = parseDate(endDate);
        if (from == null && to == null) {
            from = today.minusDays(29);
            to = today;
        } else if (from == null) {
            from = to.minusDays(29);
        } else if (to == null) {
            to = from.plusDays(29);
        }
        if (to.isBefore(from)) {           // 容错: 起止颠倒时自动交换
            LocalDate t = from; from = to; to = t;
        }
        return new LocalDateTime[]{from.atStartOfDay(), to.plusDays(1).atStartOfDay()};
    }

    /** 数据权限: CHANNEL 只能看自己; ADMIN/OPERATOR 返回 null 表示不限 */
    private Long scopeChannel() {
        return AuthContext.getChannelId();
    }

    private boolean isChannel() {
        return "CHANNEL".equals(AuthContext.getRoleCode());
    }

    private static BigDecimal bd(Object v) {
        if (v == null) return BigDecimal.ZERO;
        if (v instanceof BigDecimal b) return b;
        return new BigDecimal(String.valueOf(v));
    }

    private static long lg(Object v) {
        if (v == null) return 0L;
        if (v instanceof Number n) return n.longValue();
        return Long.parseLong(String.valueOf(v));
    }

    /** 比率, 分母为 0 时返回 0; 保留 4 位(前端按百分比展示时再乘 100) */
    private static double ratio(long num, long den) {
        return den == 0 ? 0d : BigDecimal.valueOf(num)
                .divide(BigDecimal.valueOf(den), 4, RoundingMode.HALF_UP).doubleValue();
    }

    // ------------------------------------------------------------------ 看板

    /**
     * 首页看板: 4 指标卡 + 近30日趋势 + 渠道占比 + 待办事项.
     * CHANNEL 视角: 只统计本渠道; 待审核渠道数对其无意义, 置 0。
     */
    public Map<String, Object> dashboard() {
        Long ch = scopeChannel();
        LocalDate today = LocalDate.now();
        LocalDateTime dayStart = today.atStartOfDay();
        LocalDateTime nextDay = today.plusDays(1).atStartOfDay();
        LocalDateTime monthStart = today.with(TemporalAdjusters.firstDayOfMonth()).atStartOfDay();

        Map<String, Object> todaySum = reportMapper.summary(dayStart, nextDay, ch);
        Map<String, Object> monthSum = reportMapper.summary(monthStart, nextDay, ch);
        Map<String, Object> vs = reportMapper.verifySummary(ch);

        long verified = lg(vs.get("verified"));
        long unused = lg(vs.get("unused"));

        Map<String, Object> todo = new LinkedHashMap<>();
        // 待审核渠道只对运营/管理员有意义
        todo.put("pendingAuditChannel", isChannel() ? 0L : reportMapper.pendingAuditChannel());
        todo.put("pendingRefund", reportMapper.pendingRefund(ch));
        todo.put("pendingSettleConfirm", reportMapper.pendingSettleConfirm(ch));

        LocalDateTime[] r = new LocalDateTime[]{today.minusDays(29).atStartOfDay(), nextDay};

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("todaySales", bd(todaySum.get("amount")));
        res.put("todayOrders", lg(todaySum.get("orders")));
        res.put("monthSales", bd(monthSum.get("amount")));
        res.put("monthOrders", lg(monthSum.get("orders")));
        res.put("monthRefund", bd(monthSum.get("refund")));
        res.put("verifyRate", ratio(verified, verified + unused));
        res.put("verifiedQty", verified);
        res.put("unusedQty", unused);
        res.put("voidedQty", lg(vs.get("voided")));
        res.put("todo", todo);
        res.put("trend30", reportMapper.salesTrend("day", r[0], r[1], ch, null));
        // 渠道占比是平台视角数据: 渠道账号不可见(避免透露其他渠道经营情况)
        res.put("channelShare", isChannel() ? List.of() : decorateShare(reportMapper.channelShare(r[0], r[1])));
        return res;
    }

    // ------------------------------------------------------------------ 销售趋势

    public List<Map<String, Object>> salesTrend(String startDate, String endDate,
                                                String granularity, String channelId, String productId) {
        LocalDateTime[] r = range(startDate, endDate);
        String g = ("week".equalsIgnoreCase(granularity) || "month".equalsIgnoreCase(granularity))
                ? granularity.toLowerCase() : "day";
        Long ch = scopeChannel();
        Long pid = parseLong(productId);
        // 显式指定的 channelId 仅在非渠道账号下生效, 渠道账号始终被锁定为自身
        if (ch == null) ch = parseLong(channelId);
        return reportMapper.salesTrend(g, r[0], r[1], ch, pid);
    }

    // ------------------------------------------------------------------ 产品排行

    public List<Map<String, Object>> productRank(String startDate, String endDate, String top, String channelId) {
        LocalDateTime[] r = range(startDate, endDate);
        int n = parseInt(top) == null ? 10 : Math.min(Math.max(parseInt(top), 1), 50);
        Long ch = scopeChannel();
        if (ch == null) ch = parseLong(channelId);
        return reportMapper.productRank(r[0], r[1], ch, n);
    }

    // ------------------------------------------------------------------ 渠道占比

    public List<Map<String, Object>> channelShare(String startDate, String endDate) {
        LocalDateTime[] r = range(startDate, endDate);
        return decorateShare(reportMapper.channelShare(r[0], r[1]));
    }

    /** 补算占比(ratio 字段), 供饼图直接使用 */
    private List<Map<String, Object>> decorateShare(List<Map<String, Object>> list) {
        BigDecimal total = BigDecimal.ZERO;
        for (Map<String, Object> m : list) total = total.add(bd(m.get("amount")));
        List<Map<String, Object>> out = new ArrayList<>(list.size());
        for (Map<String, Object> m : list) {
            Map<String, Object> row = new LinkedHashMap<>(m);
            BigDecimal amt = bd(m.get("amount"));
            row.put("ratio", total.compareTo(BigDecimal.ZERO) == 0 ? 0d
                    : amt.divide(total, 4, RoundingMode.HALF_UP).doubleValue());
            out.add(row);
        }
        return out;
    }

    // ------------------------------------------------------------------ 核销率

    /**
     * 核销率: 按票码游玩日期(travel_date)归集.
     * 比率 = 已核销 / (已核销 + 未使用), 作废票码不计入分母(否则退款会稀释核销率)。
     */
    public List<Map<String, Object>> verifyRate(String startDate, String endDate, String channelId) {
        LocalDate today = LocalDate.now();
        LocalDate from = parseDate(startDate);
        LocalDate to = parseDate(endDate);
        if (from == null && to == null) { from = today.minusDays(29); to = today; }
        else if (from == null) from = to.minusDays(29);
        else if (to == null) to = from.plusDays(29);
        if (to.isBefore(from)) { LocalDate t = from; from = to; to = t; }

        Long ch = scopeChannel();
        if (ch == null) ch = parseLong(channelId);

        List<Map<String, Object>> rows = reportMapper.verifyRate(from, to.plusDays(1), ch);
        List<Map<String, Object>> out = new ArrayList<>(rows.size());
        for (Map<String, Object> m : rows) {
            Map<String, Object> row = new LinkedHashMap<>(m);
            long v = lg(m.get("verified"));
            long u = lg(m.get("unused"));
            row.put("rate", ratio(v, v + u));
            out.add(row);
        }
        return out;
    }

    // ------------------------------------------------------------------ CSV 导出

    /** 生成销售明细 CSV(带 UTF-8 BOM, Excel 直接打开不乱码) */
    public String salesCsv(String startDate, String endDate, String channelId, String productId) {
        LocalDateTime[] r = range(startDate, endDate);
        Long ch = scopeChannel();
        if (ch == null) ch = parseLong(channelId);
        Long pid = parseLong(productId);

        long total = reportMapper.salesDetailCount(r[0], r[1], ch, pid);
        int limit = (int) Math.min(total, CSV_MAX_ROWS);
        List<Map<String, Object>> rows = reportMapper.salesDetail(r[0], r[1], ch, pid, limit);

        StringBuilder sb = new StringBuilder(1024);
        sb.append('\uFEFF');   // BOM
        sb.append("订单号,支付时间,渠道,产品,游玩日期,票数,订单金额,退款金额,状态\r\n");
        for (Map<String, Object> m : rows) {
            sb.append(esc(m.get("orderNo"))).append(',')
              .append(esc(m.get("payTime"))).append(',')
              .append(esc(m.get("channelName"))).append(',')
              .append(esc(m.get("productName"))).append(',')
              .append(esc(m.get("travelDate"))).append(',')
              .append(lg(m.get("qty"))).append(',')
              .append(bd(m.get("amount")).toPlainString()).append(',')
              .append(bd(m.get("refund")).toPlainString()).append(',')
              .append(esc(m.get("statusText"))).append("\r\n");
        }
        if (total > CSV_MAX_ROWS) {
            sb.append("# 共 ").append(total).append(" 条, 已截断为前 ").append(CSV_MAX_ROWS)
              .append(" 条, 请缩小查询区间\r\n");
        }
        log.info("导出销售明细: 区间 {} ~ {}, 共 {} 条, 导出 {} 条",
                r[0].toLocalDate(), r[1].toLocalDate().minusDays(1), total, rows.size());
        return sb.toString();
    }

    /** CSV 单元格转义: 含逗号/引号/换行时加引号, 内部引号翻倍; 并防 CSV 注入(首字符 =+-@ 前置单引号) */
    private String esc(Object v) {
        String s = v == null ? "" : String.valueOf(v);
        if (s.isEmpty()) return s;
        char c0 = s.charAt(0);
        if (c0 == '=' || c0 == '+' || c0 == '-' || c0 == '@') s = "'" + s;
        if (s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    /** 导出文件名用的日期段 */
    public String csvFileName(String startDate, String endDate) {
        LocalDateTime[] r = range(startDate, endDate);
        return "sales_" + r[0].format(D) + "_" + r[1].toLocalDate().minusDays(1).format(D) + ".csv";
    }
}
