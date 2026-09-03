"""ChromaDB 向量库封装(规格书 8.3).

- collection 固定为 `ticket_policy`, 相似度空间用 **cosine**:
  Chroma 默认返回的是 L2 距离, 数值没有直观阈值可言; 换成 cosine 后
  `score = 1 - distance`, 才能直接用规格书要求的 0.4 阈值做命中判定。
- vector_id 采用稳定的 `{document_id}-{chunk_index}`:
  同一文档重复入库(=重建索引)是覆盖而非追加, 不会留下孤儿向量。
- metadata 带 documentId/docTitle/chunkIndex, 删除文档时按 documentId 过滤。
"""
from __future__ import annotations

import logging
import threading

import chromadb
from chromadb.config import Settings

from . import config

log = logging.getLogger("tds-ai")

_client: chromadb.ClientAPI | None = None
_lock = threading.Lock()


def _get_client() -> chromadb.ClientAPI:
    """PersistentClient 单例(落盘到 data/chroma, 进程重启不丢)."""
    global _client
    if _client is None:
        with _lock:
            if _client is None:
                _client = chromadb.PersistentClient(
                    path=config.CHROMA_DIR,
                    settings=Settings(anonymized_telemetry=False),
                )
                log.info("chroma client ready at %s", config.CHROMA_DIR)
    return _client


def _collection():
    return _get_client().get_or_create_collection(
        name=config.CHROMA_COLLECTION,
        metadata={"hnsw:space": "cosine"},
    )


def upsert(document_id: int, doc_title: str, chunks: list[str],
           embeddings: list[list[float]]) -> list[str]:
    """写入一个文档的全部切片, 返回 vector_id 列表(与 chunks 一一对应)。"""
    if len(chunks) != len(embeddings):
        raise ValueError(f"chunks/embeddings 数量不一致: {len(chunks)} vs {len(embeddings)}")

    ids = [f"{document_id}-{i}" for i in range(len(chunks))]
    col = _collection()
    # 先清旧向量, 保证重建索引后块数变少也不会残留
    delete_document(document_id)
    col.add(
        ids=ids,
        documents=chunks,
        embeddings=embeddings,
        metadatas=[{"documentId": document_id, "docTitle": doc_title,
                    "chunkIndex": i} for i in range(len(chunks))],
    )
    return ids


def query(embedding: list[float], top_k: int | None = None) -> list[dict]:
    """检索最相似的 top_k 个切片。

    :return: [{documentId, docTitle, chunkIndex, score, content}, ...] 按 score 降序
    """
    k = top_k or config.RAG_TOP_K
    col = _collection()
    res = col.query(
        query_embeddings=[embedding],
        n_results=k,
        include=["documents", "metadatas", "distances"],
    )

    out: list[dict] = []
    docs = (res.get("documents") or [[]])[0]
    metas = (res.get("metadatas") or [[]])[0]
    dists = (res.get("distances") or [[]])[0]
    for doc, meta, dist in zip(docs, metas, dists):
        out.append({
            "documentId": (meta or {}).get("documentId"),
            "docTitle": (meta or {}).get("docTitle"),
            "chunkIndex": (meta or {}).get("chunkIndex"),
            # cosine 空间: distance = 1 - cos_sim
            "score": round(1.0 - float(dist), 4),
            "content": doc or "",
        })
    return out


def delete_document(document_id: int) -> int:
    """删除某文档的全部向量, 返回删除前存在的条数(便于日志核对)。"""
    col = _collection()
    got = col.get(where={"documentId": document_id})
    ids = got.get("ids") or []
    if ids:
        col.delete(ids=ids)
    return len(ids)


def count() -> int:
    """向量库总切片数。"""
    try:
        return _collection().count()
    except Exception as e:  # noqa: BLE001
        log.warning("chroma count failed: %s", e)
        return 0
