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
 * 定时任务日志
 * 表名: sys_job_log
 */
@Data
@TableName("sys_job_log")
public class SysJobLog {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** settleBill/stockSnapshot/orderTimeout */
    private String jobName;

    private LocalDate bizDate;

    /** 1成功 2失败 3有差异 */
    private Integer status;

    private String detail;

    private Integer costMs;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

}
