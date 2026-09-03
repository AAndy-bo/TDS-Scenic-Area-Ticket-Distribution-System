package com.huangxin.tds.controller;

import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.common.Result;
import com.huangxin.tds.entity.AiAnalysisReport;
import com.huangxin.tds.entity.AiChatMessage;
import com.huangxin.tds.entity.AiChatSession;
import com.huangxin.tds.entity.AiQueryLog;
import com.huangxin.tds.security.AuthContext;
import com.huangxin.tds.security.RequireRole;
import com.huangxin.tds.service.AiChatService;
import com.huangxin.tds.service.AiQueryService;
import com.huangxin.tds.service.AiReportService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * AI 智能接口(规格书 6.3.8 / 模块 08).
 *
 * <ul>
 *   <li>/ai/chat*  智能客服: 所有登录角色可用(本人会话隔离)</li>
 *   <li>/ai/query* 智能问数: ADMIN/OPERATOR</li>
 *   <li>/ai/report* AI 报告: ADMIN/OPERATOR</li>
 * </ul>
 *
 * @author huangxin 2026-09
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiChatService chatService;
    private final AiQueryService queryService;
    private final AiReportService reportService;

    // ---------------------------------------------------------------- 智能客服

    @PostMapping("/chat")
    public Result<Map<String, Object>> chat(@RequestBody ChatReq req) {
        return Result.ok(chatService.chat(req.sessionNo, req.question, AuthContext.getUserId()));
    }

    @GetMapping("/chat/sessions")
    public Result<List<AiChatSession>> sessions() {
        return Result.ok(chatService.listSessions(AuthContext.getUserId()));
    }

    @GetMapping("/chat/{sessionNo}/messages")
    public Result<List<AiChatMessage>> messages(@PathVariable String sessionNo) {
        return Result.ok(chatService.messages(sessionNo, AuthContext.getUserId()));
    }

    // ---------------------------------------------------------------- 智能问数

    @PostMapping("/query")
    @RequireRole({"ADMIN", "OPERATOR"})
    public Result<Map<String, Object>> query(@RequestBody QueryReq req) {
        return Result.ok(queryService.query(req.question, AuthContext.getUserId()));
    }

    @GetMapping("/query/page")
    @RequireRole({"ADMIN", "OPERATOR"})
    public Result<PageResult<AiQueryLog>> queryPage(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size) {
        return Result.ok(queryService.page(page, size, AuthContext.getUserId()));
    }

    // ---------------------------------------------------------------- AI 报告

    @PostMapping("/report/generate")
    @RequireRole({"ADMIN", "OPERATOR"})
    public Result<Map<String, Object>> generate(@RequestBody ReportGenReq req) {
        Long id = reportService.generate(req.startDate, req.endDate, req.dimension,
                AuthContext.getUserId());
        return Result.ok(Map.of("taskId", id));
    }

    @GetMapping("/report/{id}")
    @RequireRole({"ADMIN", "OPERATOR"})
    public Result<AiAnalysisReport> reportDetail(@PathVariable Long id) {
        return Result.ok(reportService.detail(id));
    }

    @GetMapping("/report/page")
    @RequireRole({"ADMIN", "OPERATOR"})
    public Result<PageResult<AiAnalysisReport>> reportPage(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size) {
        return Result.ok(reportService.page(page, size));
    }

    // ---------------------------------------------------------------- 请求体

    @Data
    public static class ChatReq {
        private String sessionNo;
        private String question;
    }

    @Data
    public static class QueryReq {
        private String question;
    }

    @Data
    public static class ReportGenReq {
        private String startDate;
        private String endDate;
        private String dimension;
    }
}
