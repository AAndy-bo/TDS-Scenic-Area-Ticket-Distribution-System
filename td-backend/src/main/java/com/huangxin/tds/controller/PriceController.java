package com.huangxin.tds.controller;

import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.common.Result;
import com.huangxin.tds.entity.ProductChannelPrice;
import com.huangxin.tds.security.RequireRole;
import com.huangxin.tds.service.PriceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 渠道分销价(规格书 4.2.3 / 6.3.3, ADMIN/OPERATOR).
 */
@RestController
@RequestMapping("/api/price")
@RequiredArgsConstructor
@RequireRole({"ADMIN", "OPERATOR"})
public class PriceController {

    private final PriceService priceService;

    @PostMapping
    public Result<Void> save(@RequestBody ProductChannelPrice price) {
        priceService.save(price);
        return Result.ok();
    }

    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        priceService.changeStatus(id, status);
        return Result.ok();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody ProductChannelPrice price) {
        price.setId(id);
        priceService.update(price);
        return Result.ok();
    }

    @GetMapping("/page")
    public Result<PageResult<ProductChannelPrice>> page(@RequestParam(required = false) Long productId,
                                                        @RequestParam(required = false) Long channelId,
                                                        @RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(defaultValue = "10") long size) {
        return Result.ok(priceService.page(productId, channelId, page, size));
    }
}
