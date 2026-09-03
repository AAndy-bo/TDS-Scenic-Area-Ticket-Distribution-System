package com.huangxin.tds.dto;

import lombok.Data;

import java.time.LocalDate;

/** 释放锁定(取消/退款) */
@Data
public class StockReleaseReq {
    private Long productId;
    private LocalDate travelDate;
    private Integer qty;
    private String bizNo;
}
