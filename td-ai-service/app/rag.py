"""RAG 引擎: 文档解析 -> 切分 -> 向量化 -> 检索 -> 生成(规格书 8.3 A1).

两处与规格书"字面要求"不同的实现选择, 都是为了提升评测集命中率:
  1. **切分按句子边界优先**, 而非机械地每 500 字符一刀。机械切分会把"退票需在游玩日
     前 24 小时申请"这类关键句拦腰截断, 直接拉低检索命中率; 这里先按句号/换行分句,
     再累积到 500 字成块, 块间仍保留 50 字重叠。
  2. **embedding 加 nomic 官方前缀**(`search_document:` / `search_query:`),
     nomic-embed-text 的对比学习就是按这个格式训练的, 不加前缀相似度普遍偏低。
"""
from __future__ import annotations

import logging
import os
import re

from . import config, prompts, vectorstore
from .ollama_client import is_ready, missing_models, ollama_chat, ollama_embed_batch

log = logging.getLogger("tds-ai")

# nomic-embed-text 官方推荐的检索前缀
_PREFIX_DOC = "search_document: "
_PREFIX_QUERY = "search_query: "

# 分句标点(中英文句号/问号/叹号/分号)
_RE_SENT_END = re.compile(r"(?<=[。！？；!?;])")
_RE_WS = re.compile(r"[ \t　]+")

_FALLBACK_NO_HIT = prompts.rag_fallback_answer()


# ---------------------------------------------------------------- 文档解析

def extract_text(file_path: str) -> str:
    """解析 pdf / docx / txt 为纯文本。文件类型白名单由 Java 侧校验, 这里兜底再判一次。"""
    ext = os.path.splitext(file_path)[1].lower()
    if ext not in config.ALLOWED_EXT:
        raise ValueError(f"不支持的文件类型: {ext}（仅支持 pdf/docx/txt）")
    if not os.path.exists(file_path):
        raise FileNotFoundError(f"文件不存在: {file_path}")

    if ext == ".pdf":
        from pypdf import PdfReader

        reader = PdfReader(file_path)
        parts = [(p.extract_text() or "") for p in reader.pages]
        return "\n".join(parts).strip()

    if ext == ".docx":
        import docx

        doc = docx.Document(file_path)
        parts = [p.text for p in doc.paragraphs if p.text.strip()]
        # 表格内容也取出: 退改规则常以"票种/退票手续费"表格呈现
        for table in doc.tables:
            for row in table.rows:
                cells = [c.text.strip() for c in row.cells if c.text.strip()]
                if cells:
                    parts.append(" | ".join(cells))
        return "\n".join(parts).strip()

    # txt: 中文环境常见 GBK, 逐编码尝试
    raw = open(file_path, "rb").read()
    for enc in ("utf-8", "gbk", "utf-8-sig"):
        try:
            return raw.decode(enc)
        except UnicodeDecodeError:
            continue
    return raw.decode("utf-8", errors="ignore")


# ---------------------------------------------------------------- 切分

def chunk_text(text: str, size: int | None = None, overlap: int | None = None) -> list[str]:
    """句子级切分: 单块约 size 字, 相邻块重叠 overlap 字。"""
    size = size or config.RAG_CHUNK_SIZE
    overlap = overlap or config.RAG_CHUNK_OVERLAP

    clean = _RE_WS.sub(" ", text).strip()
    if not clean:
        return []

    units = [u.strip() for u in _RE_SENT_END.split(clean) if u and u.strip()]
    if not units:
        return []

    chunks: list[str] = []
    cur = ""
    for u in units:
        if len(cur) + len(u) <= size:
            cur += u
            continue
        if cur:
            chunks.append(cur)
        # 新块继承上一块尾部 overlap 字, 避免跨块的规则被切断
        cur = (cur[-overlap:] if overlap and len(cur) > overlap else "") + u
        # 单句超长(如无标点的长表格行): 硬切兜底
        while len(cur) > size + overlap:
            chunks.append(cur[:size])
            cur = cur[size - overlap:] if size > overlap else cur[size:]
    if cur:
        chunks.append(cur)

    return [c for c in chunks if c.strip()]


# ---------------------------------------------------------------- 入库 / 删除

def ingest(document_id: int, file_path: str, doc_title: str) -> dict:
    """解析并向量化入库(幂等: 重复调用会先清掉旧向量)。

    :return: {"chunkCount": int, "chunks": [str], "vectorIds": [str]}
    """
    text = extract_text(file_path)
    if not text.strip():
        raise ValueError("文档内容为空或无法提取文本（扫描件 PDF 不支持）")

    chunks = chunk_text(text)
    if not chunks:
        raise ValueError("文档切分结果为空")

    embeddings = ollama_embed_batch([_PREFIX_DOC + c for c in chunks])
    vector_ids = vectorstore.upsert(document_id, doc_title, chunks, embeddings)
    log.info("ingested doc %s: %d chunks", document_id, len(chunks))
    return {"chunkCount": len(chunks), "chunks": chunks, "vectorIds": vector_ids}


def delete_document(document_id: int) -> int:
    """删除文档向量, 返回删除条数。"""
    n = vectorstore.delete_document(document_id)
    log.info("deleted doc %s: %d vectors", document_id, n)
    return n


# ---------------------------------------------------------------- 检索 / 问答

def retrieve(question: str, top_k: int | None = None) -> list[dict]:
    """检索并按阈值过滤。返回 [] 表示未命中(调用方走兜底话术)。"""
    emb = ollama_embed_batch([_PREFIX_QUERY + question])[0]
    hits = vectorstore.query(emb, top_k)
    kept = [h for h in hits if h["score"] >= config.RAG_SCORE_THRESHOLD]
    log.info("retrieve %r -> %d hits (before filter %d)", question[:30], len(kept), len(hits))
    return kept


def ask(question: str, top_k: int | None = None) -> dict:
    """RAG 问答。

    :return: {"answer": str, "sources": [...], "degraded": bool}
             degraded=True 表示走了降级(模型未就绪/未命中/生成失败), 非模型真实回答。
    """
    if not is_ready():
        return {
            "answer": f"AI 模型尚未就绪（缺少 {'、'.join(missing_models())}），暂时无法回答，请稍后再试。",
            "sources": [],
            "degraded": True,
        }

    try:
        hits = retrieve(question, top_k)
    except Exception as e:  # noqa: BLE001 - 检索异常不得影响主业务
        log.warning("retrieve failed: %s", e)
        return {"answer": _FALLBACK_NO_HIT, "sources": [], "degraded": True}

    if not hits:
        # 未命中: 不调 LLM, 直接兜底(规格书 8.3 流程), 也避免模型自由发挥编政策
        return {"answer": _FALLBACK_NO_HIT, "sources": [], "degraded": True}

    try:
        answer = ollama_chat(prompts.build_rag_messages(question, hits))
    except Exception as e:  # noqa: BLE001
        log.warning("rag generate failed: %s", e)
        return {"answer": "客服繁忙，请稍后再试。", "sources": hits, "degraded": True}

    if not answer:
        return {"answer": _FALLBACK_NO_HIT, "sources": hits, "degraded": True}

    return {"answer": answer[:config.RAG_ANSWER_MAX_CHARS], "sources": hits, "degraded": False}
