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
 * 政策文档
 * 表名: policy_document
 */
@Data
@TableName("policy_document")
public class PolicyDocument {

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    private String docTitle;

    /** 1票务政策 2退改规则 3常见问题 */
    private Integer docType;

    /** 可关联特定产品 */
    private Long relatedProductId;

    /** 原始文件名 */
    private String fileName;

    /** 存储路径 uploads/policy/ */
    private String filePath;

    /** 字节 */
    private Integer fileSize;

    private Integer chunkCount;

    /** 0待解析 1已生效 2解析失败 3已停用 */
    private Integer status;

    private String failReason;

    @TableLogic
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

}
