package com.huangxin.tds.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 回款登记请求(规格书 4.3.5). OPERATOR 登记结算单回款.
 */
@Data
public class SettlePaymentReq {

    private Long billId;

    private BigDecimal amount;

    /** 1模拟支付 2对公转账 */
    private Integer payWay;

    private String payNo;
}
