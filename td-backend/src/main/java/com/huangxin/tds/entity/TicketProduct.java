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
 * 门票产品
 * 表名: ticket_product
 */
@Data
@TableName("ticket_product")
public class TicketProduct {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属景区(逻辑外键) */
    private Long spotId;

    /** 产品名 */
    private String productName;

    /** 1成人票 2儿童票 3优惠票 4联票 */
    private Integer productType;

    /** 票面价 */
    private BigDecimal facePrice;

    /** 游玩日期起有效期天数 */
    private Integer validDays;

    /** 退改规则摘要(与知识库一致) */
    private String refundPolicyText;

    /** 产品简介 */
    private String description;

    /** 0下架 1上架 */
    private Integer status;

    @TableLogic
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

}
