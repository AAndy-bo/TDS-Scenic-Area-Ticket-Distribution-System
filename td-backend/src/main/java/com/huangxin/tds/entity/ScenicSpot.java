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
 * 景区
 * 表名: scenic_spot
 */
@Data
@TableName("scenic_spot")
public class ScenicSpot {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 景区名称 */
    private String spotName;

    private String province;

    private String city;

    private String address;

    /** 简介 */
    private String description;

    /** 1上架 0下架 */
    private Integer status;

    @TableLogic
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

}
