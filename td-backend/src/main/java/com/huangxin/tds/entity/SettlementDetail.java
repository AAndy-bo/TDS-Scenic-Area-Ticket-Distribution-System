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
 * 结算明细
 * 表名: settlement_detail
 */
@Data
@TableName("settlement_detail")
public class SettlementDetail {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long billId;

    /** 1销售 2退款 3调整 */
    private Integer detailType;

    /** 销售/退款关联订单 */
    private Long orderId;

    private BigDecimal amount;

    /** 对账差异标记 */
    private Integer diffFlag;

    private String diffReason;

    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

}
