package com.huangxin.tds.dto;

import lombok.Data;

import java.time.LocalDate;

/** 手动调整某日总库存 */
@Data
public class StockAdjustReq {
    private Long productId;
    private LocalDate travelDate;
    private Integer totalQty;
}
