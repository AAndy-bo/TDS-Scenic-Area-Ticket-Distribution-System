package com.huangxin.tds.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.common.Result;
import com.huangxin.tds.entity.TicketProduct;
import com.huangxin.tds.security.RequireRole;
import com.huangxin.tds.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 门票产品(规格书 4.2.2). 读取接口对登录用户开放(CHANNEL 仅见上架); 写操作仅 ADMIN/OPERATOR.
 */
@RestController
@RequestMapping("/api/product")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    // ---- 读取(任意登录用户) ----
    @GetMapping("/page")
    public Result<PageResult<TicketProduct>> page(@RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) Long spotId,
                                                   @RequestParam(required = false) Integer type,
                                                   @RequestParam(required = false) Integer status,
                                                   @RequestParam(defaultValue = "1") long page,
                                                   @RequestParam(defaultValue = "10") long size) {
        return Result.ok(productService.page(keyword, spotId, type, status, page, size));
    }

    @GetMapping("/list")
    public Result<List<TicketProduct>> list(@RequestParam(required = false) Integer status) {
        return Result.ok(productService.list(status));
    }

    @GetMapping("/{id}")
    public Result<TicketProduct> get(@PathVariable Long id) {
        return Result.ok(productService.get(id));
    }

    // ---- 写操作(ADMIN/OPERATOR) ----
    @RequireRole({"ADMIN", "OPERATOR"})
    @PostMapping
    public Result<Void> save(@RequestBody TicketProduct product) {
        productService.save(product);
        return Result.ok();
    }

    @RequireRole({"ADMIN", "OPERATOR"})
    @PutMapping
    public Result<Void> update(@RequestBody TicketProduct product) {
        productService.update(product);
        return Result.ok();
    }

    @RequireRole({"ADMIN", "OPERATOR"})
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        productService.changeStatus(id, status);
        return Result.ok();
    }

    @RequireRole({"ADMIN", "OPERATOR"})
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        productService.delete(id);
        return Result.ok();
    }
}
