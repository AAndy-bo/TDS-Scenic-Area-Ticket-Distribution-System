package com.huangxin.tds.controller;

import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.common.Result;
import com.huangxin.tds.entity.ScenicSpot;
import com.huangxin.tds.security.RequireRole;
import com.huangxin.tds.service.ScenicSpotService;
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

/**
 * 景区管理(规格书 4.2.1, ADMIN/OPERATOR).
 */
@RestController
@RequestMapping("/api/spot")
@RequiredArgsConstructor
@RequireRole({"ADMIN", "OPERATOR"})
public class ScenicSpotController {

    private final ScenicSpotService spotService;

    @GetMapping("/page")
    public Result<PageResult<ScenicSpot>> page(@RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) Integer status,
                                               @RequestParam(defaultValue = "1") long page,
                                               @RequestParam(defaultValue = "10") long size) {
        return Result.ok(spotService.page(keyword, status, page, size));
    }

    @GetMapping("/{id}")
    public Result<ScenicSpot> get(@PathVariable Long id) {
        return Result.ok(spotService.get(id));
    }

    @PostMapping
    public Result<Void> save(@RequestBody ScenicSpot spot) {
        spotService.save(spot);
        return Result.ok();
    }

    @PutMapping
    public Result<Void> update(@RequestBody ScenicSpot spot) {
        spotService.update(spot);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        spotService.delete(id);
        return Result.ok();
    }
}
