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
 * 结算单
 * 表名: settlement_bill
 */
@Data
@TableName("settlement_bill")
public class SettlementBill {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** STL+yyyyMMdd+渠道id+序号 */
    private String billNo;

    private Long channelId;

    /** 账期开始 */
    private LocalDate periodStart;

    /** 账期结束 */
    private LocalDate periodEnd;

    /** 应结销售额 */
    private BigDecimal salesAmount;

    /** 退款冲减 */
    private BigDecimal refundAmount;

    /** 调整项 */
    private BigDecimal adjustAmount;

    /** 应结=销售-退款+调整 */
    private BigDecimal payableAmount;

    /** 累计回款 */
    private BigDecimal paidAmount;

    /** 0待确认 1渠道已确认 2部分回款 3已结清 */
    private Integer status;

    private LocalDateTime confirmTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

}
