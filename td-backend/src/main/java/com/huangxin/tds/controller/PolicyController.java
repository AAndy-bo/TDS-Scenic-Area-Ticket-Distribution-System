package com.huangxin.tds.controller;

import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.common.Result;
import com.huangxin.tds.entity.PolicyDocument;
import com.huangxin.tds.security.AuthContext;
import com.huangxin.tds.security.RequireRole;
import com.huangxin.tds.service.PolicyService;
import lombok.Data;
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
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 政策知识库接口(规格书 6.3.8). 仅 ADMIN/OPERATOR 可管理.
 *
 * @author huangxin 2026-09
 */
@RestController
@RequestMapping("/api/policy")
@RequiredArgsConstructor
public class PolicyController {

    private final PolicyService policyService;

    /** 上传政策文档(multipart, ≤10MB, pdf/docx/txt) -> 异步/同步向量化 */
    @PostMapping("/upload")
    @RequireRole({"ADMIN", "OPERATOR"})
    public Result<Map<String, Object>> upload(@RequestParam("file") MultipartFile file,
            @RequestParam(required = false) Integer docType,
            @RequestParam(required = false) Long relatedProductId,
            @RequestParam(required = false) String docTitle) {
        Long id = policyService.upload(file, docType, relatedProductId, docTitle,
                AuthContext.getUserId());
        return Result.ok(Map.of("id", id));
    }

    /** 文档分页(可按类型/状态过滤) */
    @GetMapping("/page")
    @RequireRole({"ADMIN", "OPERATOR"})
    public Result<PageResult<PolicyDocument>> page(
            @RequestParam(required = false) Integer docType,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size) {
        return Result.ok(policyService.page(docType, status, page, size));
    }

    /** 启用/停用(停用即从向量库移除) */
    @PutMapping("/{id}/status")
    @RequireRole({"ADMIN", "OPERATOR"})
    public Result<Void> setStatus(@PathVariable Long id, @RequestBody StatusReq req) {
        policyService.setStatus(id, req.status);
        return Result.ok();
    }

    /** 删除(逻辑删除 + 向量库同步移除) */
    @DeleteMapping("/{id}")
    @RequireRole({"ADMIN", "OPERATOR"})
    public Result<Void> delete(@PathVariable Long id) {
        policyService.delete(id);
        return Result.ok();
    }

    /** 重新解析并向量化 */
    @PostMapping("/{id}/reindex")
    @RequireRole({"ADMIN", "OPERATOR"})
    public Result<Void> reindex(@PathVariable Long id) {
        policyService.reindex(id);
        return Result.ok();
    }

    @Data
    public static class StatusReq {
        private int status;
    }
}
