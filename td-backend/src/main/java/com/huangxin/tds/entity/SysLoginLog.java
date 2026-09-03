package com.huangxin.tds.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 登录日志
 * 表名: sys_login_log
 */
@Data
@TableName("sys_login_log")
public class SysLoginLog {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    /** 1登录 2登出 */
    private Integer loginType;

    private Integer success;

    private String ip;

    private String msg;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

}
