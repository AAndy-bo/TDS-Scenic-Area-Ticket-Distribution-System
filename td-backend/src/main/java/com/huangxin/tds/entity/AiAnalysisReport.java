package com.huangxin.tds.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * AI分析报告
 * 表名: ai_analysis_report
 */
@Data
@TableName("ai_analysis_report")
public class AiAnalysisReport {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String title;

    private LocalDate statRangeStart;

    private LocalDate statRangeEnd;

    /** channel/product/date */
    private String dimension;

    /** 聚合统计快照 */
    private String statData;

    private String reportText;

    /** 0生成中 1完成 2失败 */
    private Integer status;

    private Integer costMs;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

}
