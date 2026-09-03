package com.huangxin.tds.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * NL2SQL问数日志
 * 表名: ai_query_log
 */
@Data
@TableName("ai_query_log")
public class AiQueryLog {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String question;

    private String generatedSql;

    /** 0校验未通过 1通过 */
    private Integer sqlValid;

    /** 0未执行 1成功 2失败/超时 */
    private Integer execStatus;

    private Integer rowCount;

    /** LLM解读 */
    private String answerText;

    private Integer costMs;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

}
