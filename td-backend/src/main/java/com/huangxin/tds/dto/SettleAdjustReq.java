package com.huangxin.tds.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 结算调整明细请求(规格书 4.3.5). OPERATOR 添加补偿/违约金等调整项.
 */
@Data
public class SettleAdjustReq {

    private BigDecimal amount;

    private String remark;
}
