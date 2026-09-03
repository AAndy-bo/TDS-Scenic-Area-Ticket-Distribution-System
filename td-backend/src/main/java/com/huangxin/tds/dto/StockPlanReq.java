package com.huangxin.tds.dto;

import lombok.Data;

import java.time.LocalDate;

/** 批量生成库存计划 */
@Data
public class StockPlanReq {
    private Long productId;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer dailyQty;
}
