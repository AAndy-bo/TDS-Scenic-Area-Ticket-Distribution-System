package com.huangxin.tds.controller;

import com.huangxin.tds.common.Result;
import com.huangxin.tds.security.RequireRole;
import com.huangxin.tds.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 统计报表接口(规格书 6.3.7 / 模块 08).
 *
 * <p>权限: 看板对所有登录角色开放(内容按角色过滤); 明细类报表仅 ADMIN/OPERATOR。
 * 所有日期参数允许为空(前端列表页默认传空串), 空值时走"近 30 天"默认区间。
 */
@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    /** 首页看板: 今日/本月销售额、订单数、核销率、待办事项; CHANNEL 仅看本渠道 */
    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard() {
        return Result.ok(reportService.dashboard());
    }

    /** 销售趋势折线: 粒度 day(默认)/week/month, 可按渠道与产品过滤 */
    @GetMapping("/sales-trend")
    @RequireRole({"ADMIN", "OPERATOR"})
    public Result<List<Map<String, Object>>> salesTrend(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String granularity,
            @RequestParam(required = false) String channelId,
            @RequestParam(required = false) String productId) {
        return Result.ok(reportService.salesTrend(startDate, endDate, granularity, channelId, productId));
    }

    /** 产品销量/销售额排行(柱状图) */
    @GetMapping("/product-rank")
    @RequireRole({"ADMIN", "OPERATOR"})
    public Result<List<Map<String, Object>>> productRank(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String top,
            @RequestParam(required = false) String channelId) {
        return Result.ok(reportService.productRank(startDate, endDate, top, channelId));
    }

    /** 渠道销售占比(饼图) */
    @GetMapping("/channel-share")
    @RequireRole({"ADMIN", "OPERATOR"})
    public Result<List<Map<String, Object>>> channelShare(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return Result.ok(reportService.channelShare(startDate, endDate));
    }

    /** 核销率统计: 按游玩日期归集 */
    @GetMapping("/verify-rate")
    @RequireRole({"ADMIN", "OPERATOR"})
    public Result<List<Map<String, Object>>> verifyRate(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String channelId) {
        return Result.ok(reportService.verifyRate(startDate, endDate, channelId));
    }

    /** 导出销售明细 CSV(带 BOM, Excel 直接打开不乱码) */
    @GetMapping("/export/sales")
    @RequireRole({"ADMIN", "OPERATOR"})
    public ResponseEntity<byte[]> exportSales(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String channelId,
            @RequestParam(required = false) String productId) {
        String csv = reportService.salesCsv(startDate, endDate, channelId, productId);
        String name = reportService.csvFileName(startDate, endDate);
        HttpHeaders h = new HttpHeaders();
        h.setContentType(new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8));
        h.set(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"" + name + "\"; filename*=UTF-8''"
                        + URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20"));
        return new ResponseEntity<>(csv.getBytes(StandardCharsets.UTF_8), h, org.springframework.http.HttpStatus.OK);
    }
}
