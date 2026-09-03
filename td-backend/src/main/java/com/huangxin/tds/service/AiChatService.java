package com.huangxin.tds.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.huangxin.tds.ai.AiGateway;
import com.huangxin.tds.common.BizException;
import com.huangxin.tds.common.ForbiddenException;
import com.huangxin.tds.entity.AiChatMessage;
import com.huangxin.tds.entity.AiChatSession;
import com.huangxin.tds.mapper.AiChatMessageMapper;
import com.huangxin.tds.mapper.AiChatSessionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 智能客服(RAG 问答)服务(规格书 6.3.8 / 模块 08 A1).
 *
 * <p>所有登录角色可用; 会话归本人所有, 跨用户访问抛 ForbiddenException。
 * 调用链路: 存用户消息 -> AI 微服务 /rag/ask -> 存助手消息(含来源引用) -> 返回。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiChatService {

    private static final int ROLE_USER = 0;
    private static final int ROLE_ASSISTANT = 1;

    private final AiChatSessionMapper sessionMapper;
    private final AiChatMessageMapper messageMapper;
    private final AiGateway aiGateway;

    /** 发送消息; sessionNo 为空则新建会话 */
    @SuppressWarnings("unchecked")
    public Map<String, Object> chat(String sessionNo, String question, Long userId) {
        if (question == null || question.isBlank()) {
            throw new BizException(400, "问题不能为空");
        }

        AiChatSession session;
        if (sessionNo == null || sessionNo.isBlank()) {
            session = new AiChatSession();
            session.setSessionNo(genSessionNo());
            session.setUserId(userId);
            session.setTitle(question.length() > 30 ? question.substring(0, 30) : question);
            session.setMessageCount(0);
            session.setCreateTime(LocalDateTime.now());
            session.setUpdateTime(LocalDateTime.now());
            sessionMapper.insert(session);
        } else {
            session = sessionMapper.selectOne(new QueryWrapper<AiChatSession>()
                    .eq("session_no", sessionNo).eq("user_id", userId));
            if (session == null) {
                throw new ForbiddenException("会话不存在或无权访问");
            }
        }

        // 1) 存用户消息
        AiChatMessage um = new AiChatMessage();
        um.setSessionId(session.getId());
        um.setRole(ROLE_USER);
        um.setContent(question);
        um.setCreateTime(LocalDateTime.now());
        messageMapper.insert(um);

        // 2) 调 AI 微服务
        Map<String, Object> resp = aiGateway.post("/rag/ask",
                Map.of("question", question), Map.class);
        String answer = String.valueOf(resp.getOrDefault("answer", ""));
        boolean degraded = Boolean.TRUE.equals(resp.get("degraded"));
        List<Map<String, Object>> sources = (List<Map<String, Object>>) resp
                .getOrDefault("sources", List.of());

        // 3) 存助手消息(含来源引用 + 最高检索分)
        AiChatMessage am = new AiChatMessage();
        am.setSessionId(session.getId());
        am.setRole(ROLE_ASSISTANT);
        am.setContent(answer);
        am.setCreateTime(LocalDateTime.now());
        if (!sources.isEmpty()) {
            am.setSourceDocIds(sources.stream()
                    .map(s -> String.valueOf(s.get("documentId")))
                    .collect(Collectors.joining(",")));
            Object sc = sources.get(0).get("score");
            am.setRetrieveScore(sc == null ? null : new BigDecimal(String.valueOf(sc)));
        }
        messageMapper.insert(am);

        session.setMessageCount(session.getMessageCount() + 1);
        session.setUpdateTime(LocalDateTime.now());
        sessionMapper.updateById(session);

        // 4) 组装来源视图(供前端展示 chips + 命中片段)
        List<Map<String, Object>> sourceView = sources.stream().map(s -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("documentId", s.get("documentId"));
            m.put("docTitle", s.get("docTitle"));
            m.put("score", s.get("score"));
            m.put("snippet", s.get("content"));
            return m;
        }).toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sessionId", session.getId());
        out.put("sessionNo", session.getSessionNo());
        out.put("answer", answer);
        out.put("sources", sourceView);
        out.put("degraded", degraded);
        return out;
    }

    /** 我的会话列表 */
    public List<AiChatSession> listSessions(Long userId) {
        return sessionMapper.selectList(new QueryWrapper<AiChatSession>()
                .eq("user_id", userId).orderByDesc("update_time"));
    }

    /** 某会话的历史消息(本人) */
    public List<AiChatMessage> messages(String sessionNo, Long userId) {
        AiChatSession session = sessionMapper.selectOne(new QueryWrapper<AiChatSession>()
                .eq("session_no", sessionNo).eq("user_id", userId));
        if (session == null) {
            throw new ForbiddenException("会话不存在或无权访问");
        }
        return messageMapper.selectList(new QueryWrapper<AiChatMessage>()
                .eq("session_id", session.getId()).orderByAsc("create_time"));
    }

    private String genSessionNo() {
        return "CH" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + (int) (Math.random() * 9000 + 1000);
    }
}
