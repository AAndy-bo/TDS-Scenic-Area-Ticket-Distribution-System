package com.huangxin.tds.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huangxin.tds.ai.AiGateway;
import com.huangxin.tds.common.BizException;
import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.entity.AiQueryLog;
import com.huangxin.tds.mapper.AiQueryLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 智能问数(NL2SQL)服务(规格书 6.3.8 / 模块 08 A2).
 *
 * <p>仅 ADMIN/OPERATOR。调用链路走 AI 微服务 /nlquery(生成->安全校验->只读执行->解读),
 * 这里只负责落库留痕(ai_query_log) 并透传结果。安全校验在 Python 侧 sql_guard 完成。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiQueryService {

    private final AiQueryLogMapper logMapper;
    private final AiGateway aiGateway;

    @SuppressWarnings("unchecked")
    public Map<String, Object> query(String question, Long userId) {
        if (question == null || question.isBlank()) {
            throw new BizException(400, "问题不能为空");
        }
        try {
            Map<String, Object> resp = aiGateway.post("/nlquery",
                    Map.of("question", question), Map.class);
            saveLog(userId, question, String.valueOf(resp.getOrDefault("sql", "")),
                    Boolean.TRUE.equals(resp.get("valid")),
                    Boolean.TRUE.equals(resp.get("valid")) ? 1 : 0,
                    toInt(resp.get("rowCount")), String.valueOf(resp.getOrDefault("answer", "")),
                    toInt(resp.get("costMs")), String.valueOf(resp.getOrDefault("errorMsg", "")));
            return resp;
        } catch (BizException e) {
            saveLog(userId, question, null, false, 0, 0, null, 0, e.getMessage());
            throw e;
        }
    }

    /** 问数历史(本人) */
    public PageResult<AiQueryLog> page(long page, long size, Long userId) {
        Page<AiQueryLog> pg = new Page<>(page, size);
        QueryWrapper<AiQueryLog> qw = new QueryWrapper<>();
        qw.eq("user_id", userId).orderByDesc("create_time");
        logMapper.selectPage(pg, qw);
        return new PageResult<>(pg.getTotal(), pg.getRecords());
    }

    private void saveLog(Long userId, String question, String sql, boolean valid,
                         int execStatus, int rowCount, String answer, int costMs, String err) {
        AiQueryLog log = new AiQueryLog();
        log.setUserId(userId);
        log.setQuestion(question);
        log.setGeneratedSql(sql);
        log.setSqlValid(valid ? 1 : 0);
        log.setExecStatus(execStatus);
        log.setRowCount(rowCount);
        log.setAnswerText(answer);
        log.setCostMs(costMs);
        log.setCreateTime(LocalDateTime.now());
        logMapper.insert(log);
    }

    private int toInt(Object v) {
        return v == null ? 0 : ((Number) v).intValue();
    }
}
