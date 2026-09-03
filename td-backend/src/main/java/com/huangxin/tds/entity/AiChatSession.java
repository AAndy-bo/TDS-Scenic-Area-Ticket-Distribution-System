package com.huangxin.tds.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 智能客服会话
 * 表名: ai_chat_session
 */
@Data
@TableName("ai_chat_session")
public class AiChatSession {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    private String sessionNo;

    private Long userId;

    /** 取首问前20字 */
    private String title;

    private Integer messageCount;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

}
