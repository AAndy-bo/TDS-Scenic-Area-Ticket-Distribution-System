package com.huangxin.tds.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 用户视图(脱敏: 不含 password) */
@Data
public class UserVO {
    private Long id;
    private String username;
    private String realName;
    private String phone;
    private Integer status;
    private Long channelId;
    private String roleCode;
    private String roleName;
    private LocalDateTime createTime;
}
