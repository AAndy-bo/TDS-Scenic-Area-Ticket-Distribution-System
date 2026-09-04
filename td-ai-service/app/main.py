"""TDS AI 微服务入口(规格书 8.5).

职责: RAG 问答 / NL2SQL / 分析报告文本生成。
对业务 MySQL **只读**; 业务变更一律走 td-backend。

接口一览(全部需要 X-Internal-Token, /health 除外):
    POST /rag/ingest      文档解析入库      {documentId, filePath, docTitle} -> {chunkCount, chunks, vectorIds}
    POST /rag/ask         RAG 问答          {question, topK} -> {answer, sources, degraded}
    POST /rag/delete      删除文档向量      {documentId} -> {ok, deleted}
    POST /nlquery         NL2SQL 问数       {question} -> {sql, columns, rows, answer, valid, errorMsg, costMs}
    POST /analysis/report 分析报告          {statJson, rangeStart, rangeEnd, dimension} -> {reportMarkdown, degraded}
    GET  /health          健康检查(含 Ollama 就绪状态)

降级原则(规格书 14.6 红线): AI 不可用时返回固定话术 + degraded=true,
**绝不抛 5xx 让 Java 侧报错**, 保证主业务链路不受影响。
"""
import logging
import time
from typing import Any

from fastapi import Depends, FastAPI, Header, HTTPException
from pydantic import BaseModel, Field

# 支持以脚本方式直接运行: python app/main.py
# 脚本模式下 __package__ 为空, 相对导入无法解析; 这里把项目根加入 sys.path
# 并补上包名, 让下面的 `from . import ...` 仍能正确工作。
# 通过 uvicorn / -m 启动时 __package__ 已是 "app", 此块不生效。
if __package__ in (None, ""):
    import os
    import sys

    sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    __package__ = "app"

from . import analysis, config, nl2sql, rag, vectorstore
from .ollama_client import is_ready, missing_models, ollama_health

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s %(message)s")
log = logging.getLogger("tds-ai")

app = FastAPI(title="td-ai-service", version="1.0.0")


def require_internal_token(x_internal_token: str = Header(default="")):
    """服务间调用鉴权: Java 侧 AiGateway 必须携带 X-Internal-Token。"""
    if x_internal_token != config.INTERNAL_TOKEN:
        raise HTTPException(status_code=401, detail="invalid internal token")


# ---------------------------------------------------------------- 健康检查

@app.get("/health")
def health():
    """健康检查: 含 Ollama 连通性与模型就绪状态(不要求内部 token, 供 Java 侧探测)。"""
    llm = ollama_health()
    miss = missing_models()
    return {
        "status": "UP",
        "service": "td-ai-service",
        "llmReady": not miss,
        "llm": llm,
        "missingModels": miss,
        "vectorCount": vectorstore.count(),
        "models": {"llm": config.LLM_MODEL, "embed": config.EMBED_MODEL},
        "time": time.strftime("%Y-%m-%d %H:%M:%S"),
    }


# ---------------------------------------------------------------- RAG

class IngestReq(BaseModel):
    documentId: int
    filePath: str
    docTitle: str = ""


@app.post("/rag/ingest", dependencies=[Depends(require_internal_token)])
def rag_ingest(req: IngestReq):
    """文档解析 + 切分 + 向量化入库(幂等)。异常时返回 ok=False, 由 Java 侧置"解析失败"。"""
    try:
        result = rag.ingest(req.documentId, req.filePath, req.docTitle or "未命名文档")
        return {"ok": True, **result}
    except Exception as e:  # noqa: BLE001 - 解析失败是业务预期内的, 不抛 5xx
        log.warning("ingest failed doc=%s: %s", req.documentId, e)
        return {"ok": False, "errorMsg": str(e), "chunkCount": 0}


class AskReq(BaseModel):
    question: str = Field(min_length=1, max_length=500)
    topK: int | None = None


@app.post("/rag/ask", dependencies=[Depends(require_internal_token)])
def rag_ask(req: AskReq):
    """RAG 问答。未命中/模型未就绪均返回兜底话术 + degraded=true。"""
    return rag.ask(req.question, req.topK)


class DeleteReq(BaseModel):
    documentId: int


@app.post("/rag/delete", dependencies=[Depends(require_internal_token)])
def rag_delete(req: DeleteReq):
    n = rag.delete_document(req.documentId)
    return {"ok": True, "deleted": n}


# ---------------------------------------------------------------- NL2SQL

class NlQueryReq(BaseModel):
    question: str = Field(min_length=1, max_length=500)


@app.post("/nlquery", dependencies=[Depends(require_internal_token)])
def nl_query(req: NlQueryReq):
    """自然语言查数: 生成 -> 安全校验 -> 只读执行 -> 解读。"""
    return nl2sql.run(req.question)


# ---------------------------------------------------------------- 分析报告

class ReportReq(BaseModel):
    statJson: dict[str, Any]
    rangeStart: str = ""
    rangeEnd: str = ""
    dimension: str = "date"


@app.post("/analysis/report", dependencies=[Depends(require_internal_token)])
def analysis_report(req: ReportReq):
    """基于 Java 侧聚合好的统计 JSON 生成 Markdown 分析报告。"""
    return analysis.generate(req.statJson, req.rangeStart, req.rangeEnd, req.dimension)


if __name__ == "__main__":
    import uvicorn

    # 端口 8000 与 docs/部署手册.md、tools/start-all.bat 保持一致
    uvicorn.run(app, host="127.0.0.1", port=8000)
