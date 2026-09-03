package com.huangxin.tds.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 日历库存
 * 表名: ticket_stock
 */
@Data
@TableName("ticket_stock")
public class TicketStock {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long productId;

    /** 游玩日期 */
    private LocalDate travelDate;

    /** 计划总量 */
    private Integer totalQty;

    /** 锁定(待支付占用) */
    private Integer lockedQty;

    /** 已售(已支付) */
    private Integer soldQty;

    /** 乐观锁版本号 */
    @Version
    private Integer version;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

}
