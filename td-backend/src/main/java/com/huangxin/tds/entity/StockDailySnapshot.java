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
 * 库存每日快照(规格书4.3.2 StockSnapshotJob落点, 6.3.4/7.3.4 快照查询数据源)
 * 表名: stock_daily_snapshot
 */
@Data
@TableName("stock_daily_snapshot")
public class StockDailySnapshot {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 产品ID */
    private Long productId;

    /** 快照日期(StockSnapshotJob 每日生成) */
    private LocalDate snapshotDate;

    /** 当日计划总量 */
    private Integer totalQty;

    /** 当日期末锁定量 */
    private Integer lockedQty;

    /** 当日期末已售量 */
    private Integer soldQty;

    /** 当日期末可售=total-locked-sold */
    private Integer availableQty;

    /** 较上一日快照 total 变化量 */
    private Integer diffTotal;

    /** 较上一日快照 sold 变化量(当日销量) */
    private Integer diffSold;

    /** 较上一日快照 available 变化量 */
    private Integer diffAvailable;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

}
