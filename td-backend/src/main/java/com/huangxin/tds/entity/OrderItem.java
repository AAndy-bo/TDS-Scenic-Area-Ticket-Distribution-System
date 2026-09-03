package com.huangxin.tds.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 订单明细
 * 表名: order_item
 */
@Data
@TableName("order_item")
public class OrderItem {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private Long productId;

    /** 产品名快照 */
    private String productName;

    private LocalDate travelDate;

    private Integer quantity;

    /** 渠道价快照 */
    private BigDecimal unitPrice;

    private BigDecimal subtotal;

    private Integer refundedQty;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

}
