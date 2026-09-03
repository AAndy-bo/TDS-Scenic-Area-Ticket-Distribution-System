package com.huangxin.tds.dto;

import lombok.Data;

/** 渠道商审核请求 */
@Data
public class AuditReq {
    /** true=通过 false=驳回 */
    private Boolean approved;
    /** 驳回理由(驳回时必填) */
    private String rejectReason;
}
