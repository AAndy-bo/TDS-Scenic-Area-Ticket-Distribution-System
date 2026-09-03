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
 * 库存变更流水
 * 表名: stock_sync_log
 */
@Data
@TableName("stock_sync_log")
public class StockSyncLog {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long productId;

    private LocalDate travelDate;

    /** 1下单锁定 2支付扣减 3取消释放 4退款释放 5手动调整 6计划生成 */
    private Integer changeType;

    /** 变更数量(带方向) */
    private Integer changeQty;

    /** 变更前可售 */
    private Integer beforeQty;

    /** 变更后可售 */
    private Integer afterQty;

    /** 关联单号(订单号/手工) */
    private String bizNo;

    /** 操作人 */
    private Long operatorId;

    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

}
