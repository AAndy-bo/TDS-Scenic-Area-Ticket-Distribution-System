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
 * 票码
 * 表名: ticket_code
 */
@Data
@TableName("ticket_code")
public class TicketCode {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 22位票码(含Luhn校验位) */
    private String ticketCode;

    private Long orderId;

    private Long orderItemId;

    /** 冗余加速渠道查询 */
    private Long channelId;

    /** 冗余自明细 */
    private Long productId;

    /** 冗余自明细,核销校验用 */
    private LocalDate travelDate;

    /** 0未使用 1已核销 2已作废 */
    private Integer status;

    private LocalDateTime verifyTime;

    private Long verifyUserId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

}
