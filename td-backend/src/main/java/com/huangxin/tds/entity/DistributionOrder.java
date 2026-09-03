package com.huangxin.tds.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 分销订单主表
 * 表名: distribution_order
 */
@Data
@TableName("distribution_order")
public class DistributionOrder {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 订单号 TDS+yyyyMMdd+6位序列 */
    private String orderNo;

    private Long channelId;

    /** 订单总额=Σ明细 */
    private BigDecimal totalAmount;

    /** 累计退款额 */
    private BigDecimal refundAmount;

    /** 0待支付 1已出票 2部分核销 3已完成 4已取消 5退款中 6已退款 */
    private Integer status;

    private LocalDateTime payTime;

    private LocalDateTime cancelTime;

    private LocalDateTime finishTime;

    private String remark;

    /** 退款原因(渠道商申请时填写) */
    private String refundReason;

    /** 退款申请时间 */
    private LocalDateTime refundApplyTime;

    /** 退款审核时间 */
    private LocalDateTime refundAuditTime;

    /** 审核人(平台运营) */
    private Long refundAuditorId;

    /** 审核意见(驳回时必填) */
    private String refundAuditRemark;

    @TableLogic
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

}
