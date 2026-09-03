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
 * 支付/回款流水
 * 表名: payment_record
 */
@Data
@TableName("payment_record")
public class PaymentRecord {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 1订单支付 2订单退款 3结算回款 */
    private Integer bizType;

    /** 订单号或结算单号 */
    private String bizNo;

    private Long channelId;

    private BigDecimal amount;

    /** 1模拟支付 2对公转账 */
    private Integer payWay;

    /** 流水号 */
    private String payNo;

    private LocalDateTime payTime;

    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

}
