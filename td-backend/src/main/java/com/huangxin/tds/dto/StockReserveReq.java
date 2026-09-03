package com.huangxin.tds.dto;

import lombok.Data;

import java.time.LocalDate;

/** 锁定库存(下单占用) */
@Data
public class StockReserveReq {
    private Long productId;
    private LocalDate travelDate;
    private Integer qty;
    private String bizNo;
}
