package com.huangxin.tds.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 渠道商
 * 表名: channel
 */
@Data
@TableName("channel")
public class Channel {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 渠道商名称 */
    private String channelName;

    /** 联系人 */
    private String contactName;

    /** 联系电话 */
    private String contactPhone;

    /** 营业执照号 */
    private String licenseNo;

    /** 结算方式 1预付 2月结 */
    private Integer settleType;

    /** 0待审核 1正常 2驳回 3冻结 */
    private Integer status;

    /** 驳回理由 */
    private String rejectReason;

    @TableLogic
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

}
