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
 * 渠道分销价
 * 表名: product_channel_price
 */
@Data
@TableName("product_channel_price")
public class ProductChannelPrice {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long productId;

    private Long channelId;

    /** 分销价(<=票面价, 业务层校验) */
    private BigDecimal price;

    /** 生效开始 */
    private LocalDate startDate;

    /** 生效结束 */
    private LocalDate endDate;

    /** 1生效 0停用 */
    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

}
