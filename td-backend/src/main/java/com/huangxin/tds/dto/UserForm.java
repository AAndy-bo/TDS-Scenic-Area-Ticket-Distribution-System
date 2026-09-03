package com.huangxin.tds.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 用户新增/修改表单(ADMIN) */
@Data
public class UserForm {
    private Long id;            // 修改时必填
    @NotBlank(message = "用户名不能为空")
    private String username;
    private String realName;
    private String phone;
    private String password;    // 新增时可空(默认 123456), 修改时不传则不变
    private Integer status;     // 1启用 0禁用
    private Long channelId;     // CHANNEL 角色必填
    @NotBlank(message = "角色不能为空")
    private String roleCode;    // ADMIN / OPERATOR / CHANNEL
}
