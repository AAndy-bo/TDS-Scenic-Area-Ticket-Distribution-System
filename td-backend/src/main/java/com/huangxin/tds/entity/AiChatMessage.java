package com.huangxin.tds.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 智能客服消息
 * 表名: ai_chat_message
 */
@Data
@TableName("ai_chat_message")
public class AiChatMessage {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long sessionId;

    /** 1用户 2助手 */
    private Integer role;

    private String content;

    /** RAG命中来源文档id列表 */
    private String sourceDocIds;

    /** 最高相似度 */
    private BigDecimal retrieveScore;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

}
