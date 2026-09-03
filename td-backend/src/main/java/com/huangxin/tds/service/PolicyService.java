package com.huangxin.tds.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huangxin.tds.ai.AiGateway;
import com.huangxin.tds.common.BizException;
import com.huangxin.tds.common.PageResult;
import com.huangxin.tds.entity.PolicyDocument;
import com.huangxin.tds.mapper.PolicyDocumentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 政策知识库服务(规格书 6.3.8 / 模块 08).
 *
 * <p>负责文档落地(本地磁盘) + 调 AI 微服务向量化入库(透传) + 状态机管理。
 * 向量本身存在 Python 侧 Chroma, Java 只存文档元信息(标题/类型/块数/状态)。
 *
 * <p>状态枚举: 0 解析中 / 1 已启用(已建索引) / 2 已停用(已从向量库移除) / 3 解析失败。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PolicyService {

    private static final long MAX_SIZE = 10L * 1024 * 1024;
    private static final Set<String> ALLOWED_EXT = Set.of(".pdf", ".docx", ".txt");
    static final int STATUS_PARSING = 0;
    static final int STATUS_ENABLED = 1;
    static final int STATUS_DISABLED = 2;
    static final int STATUS_FAILED = 3;

    private final PolicyDocumentMapper documentMapper;
    private final AiGateway aiGateway;

    @Value("${tds.file.upload-dir:./data/uploads}")
    private String uploadDir;

    // ---------------------------------------------------------------- 上传

    public Long upload(MultipartFile file, Integer docType, Long relatedProductId,
                       String docTitle, Long userId) {
        String original = file.getOriginalFilename();
        if (original == null || original.isBlank()) {
            throw new BizException(400, "文件名不能为空");
        }
        String ext = original.substring(original.lastIndexOf('.')).toLowerCase();
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BizException(400, "仅支持 pdf/docx/txt 格式");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BizException(400, "文件大小不能超过 10MB");
        }

        String safeName = System.currentTimeMillis() + "_"
                + original.replaceAll("[^\\w.\\u4e00-\\u9fa5-]", "_");
        // 解析为绝对路径: transferTo 对相对路径会按 Tomcat 临时目录解析, 导致目录不存在
        File dir = new File(uploadDir);
        if (!dir.isAbsolute()) {
            dir = new File(System.getProperty("user.dir"), uploadDir);
        }
        dir.mkdirs();
        File target = new File(dir, safeName);
        try {
            file.transferTo(target);
        } catch (IOException e) {
            throw new BizException(9999, "文件保存失败: " + e.getMessage());
        }

        PolicyDocument doc = new PolicyDocument();
        doc.setDocTitle(docTitle == null || docTitle.isBlank() ? original : docTitle);
        doc.setDocType(docType == null ? 0 : docType);
        doc.setRelatedProductId(relatedProductId);
        doc.setFileName(original);
        doc.setFilePath(target.getAbsolutePath());
        doc.setFileSize((int) file.getSize());
        doc.setChunkCount(0);
        doc.setStatus(STATUS_PARSING);
        doc.setDeleted(0);
        doc.setCreateTime(LocalDateTime.now());
        doc.setUpdateTime(LocalDateTime.now());
        documentMapper.insert(doc);

        // 同步向量化(小文档秒级, 前端轮询即可见结果); AI 不可用时降级为"解析失败"
        ingest(doc.getId(), doc.getFilePath(), doc.getDocTitle());
        return doc.getId();
    }

    // ---------------------------------------------------------------- 分页

    public PageResult<PolicyDocument> page(Integer docType, Integer status, long page, long size) {
        Page<PolicyDocument> pg = new Page<>(page, size);
        QueryWrapper<PolicyDocument> qw = new QueryWrapper<>();
        qw.eq("deleted", 0);
        if (docType != null) qw.eq("doc_type", docType);
        if (status != null) qw.eq("status", status);
        qw.orderByDesc("create_time");
        documentMapper.selectPage(pg, qw);
        return new PageResult<>(pg.getTotal(), pg.getRecords());
    }

    // ---------------------------------------------------------------- 启停

    public void setStatus(Long id, int status) {
        PolicyDocument doc = get(id);
        if (status == STATUS_DISABLED) {
            // 停用: 从向量库移除(规格书要求), 记录仍保留
            try {
                aiGateway.post("/rag/delete", Map.of("documentId", id), Map.class);
            } catch (BizException e) {
                log.warn("rag delete failed on disable doc={}: {}", id, e.getMessage());
            }
            updateStatus(id, STATUS_DISABLED, null);
        } else if (status == STATUS_ENABLED) {
            if (doc.getStatus() != STATUS_ENABLED) {
                ingest(id, doc.getFilePath(), doc.getDocTitle());
            } else {
                updateStatus(id, STATUS_ENABLED, null);
            }
        } else {
            throw new BizException(400, "不支持的状态值: " + status);
        }
    }

    // ---------------------------------------------------------------- 删除(逻辑)

    public void delete(Long id) {
        get(id);
        try {
            aiGateway.post("/rag/delete", Map.of("documentId", id), Map.class);
        } catch (BizException e) {
            log.warn("rag delete failed on delete doc={}: {}", id, e.getMessage());
        }
        PolicyDocument upd = new PolicyDocument();
        upd.setId(id);
        upd.setDeleted(1);
        upd.setUpdateTime(LocalDateTime.now());
        documentMapper.updateById(upd);
    }

    // ---------------------------------------------------------------- 重建索引

    public void reindex(Long id) {
        PolicyDocument doc = get(id);
        ingest(id, doc.getFilePath(), doc.getDocTitle());
    }

    // ---------------------------------------------------------------- 内部

    private void ingest(Long docId, String absPath, String docTitle) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> resp = aiGateway.post("/rag/ingest",
                    Map.of("documentId", docId, "filePath", absPath, "docTitle", docTitle),
                    Map.class);
            boolean ok = Boolean.TRUE.equals(resp.get("ok"));
            int chunkCount = resp.get("chunkCount") == null ? 0
                    : ((Number) resp.get("chunkCount")).intValue();
            if (ok) {
                PolicyDocument upd = new PolicyDocument();
                upd.setId(docId);
                upd.setChunkCount(chunkCount);
                upd.setStatus(STATUS_ENABLED);
                upd.setUpdateTime(LocalDateTime.now());
                documentMapper.updateById(upd);
            } else {
                markFailed(docId, String.valueOf(resp.getOrDefault("errorMsg", "解析失败")));
            }
        } catch (BizException e) {
            // AI 挂了不阻断上传, 标记为解析失败, 用户可稍后重建索引
            markFailed(docId, e.getMessage());
        }
    }

    private void markFailed(Long docId, String reason) {
        PolicyDocument upd = new PolicyDocument();
        upd.setId(docId);
        upd.setStatus(STATUS_FAILED);
        upd.setFailReason(reason);
        upd.setUpdateTime(LocalDateTime.now());
        documentMapper.updateById(upd);
    }

    private void updateStatus(Long id, int status, String failReason) {
        PolicyDocument upd = new PolicyDocument();
        upd.setId(id);
        upd.setStatus(status);
        upd.setFailReason(failReason);
        upd.setUpdateTime(LocalDateTime.now());
        documentMapper.updateById(upd);
    }

    private PolicyDocument get(Long id) {
        PolicyDocument doc = documentMapper.selectById(id);
        if (doc == null || (doc.getDeleted() != null && doc.getDeleted() == 1)) {
            throw new BizException(400, "文档不存在");
        }
        return doc;
    }
}
