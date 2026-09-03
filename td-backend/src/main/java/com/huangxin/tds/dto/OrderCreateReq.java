package com.huangxin.tds.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 下单请求(规格书 4.3.3 / 6.3.5). 含多个 [产品, 游玩日期, 数量] 明细.
 */
@Data
public class OrderCreateReq {

    private List<Item> items;

    @Data
    public static class Item {
        private Long productId;
        private LocalDate travelDate;
        private Integer quantity;
    }
}
