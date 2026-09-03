package com.huangxin.tds.dto;

import lombok.Data;

/**
 * 退款审核请求(规格书 4.3.3). OPERATOR 审核渠道退款申请.
 */
@Data
public class RefundAuditReq {

    /** true=通过(票码作废+释放库存+退款明细), false=驳回(回退已出票) */
    private Boolean approved;

    private String reason;
}
