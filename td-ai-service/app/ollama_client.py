"""Ollama 客户端(M0 阶段: 仅探活 + 生成壳, 模型延后下载).

设计要点(规格书 14.6 红线):
  - 所有调用走 httpx 且带超时, 任何异常都吞掉返回 ready=False, 绝不让 AI 服务启动失败;
  - 业务侧通过 AiGateway 探测 llmReady, AI 未就绪时走降级文案, 不影响主流程。
"""
import logging

import httpx

from . import config

log = logging.getLogger("tds-ai")


def _satisfied(want: str, available: list[str]) -> bool:
    """模型是否已就绪: 容忍 tag 差异(配置写 `nomic-embed-text`, Ollama 实际为 `:latest`)。"""
    base = want.split(":")[0]
    return any(n == want or n.split(":")[0] == base for n in available)


_HEALTH_TIMEOUT = 3.0
_GEN_TIMEOUT = 60.0


def ollama_health() -> dict:
    """探测 Ollama 是否可用。返回 {'ready': bool, 'model': str, 'detail': str}"""
    try:
        resp = httpx.get(f"{config.OLLAMA_BASE_URL}/api/tags", timeout=_HEALTH_TIMEOUT)
        if resp.status_code == 200:
            models = [m.get("name") for m in resp.json().get("models", [])]
            ready = _satisfied(config.LLM_MODEL, models)
            return {
                "ready": ready,
                "model": config.LLM_MODEL,
                "availableModels": models,
                "detail": "ok" if ready else f"model {config.LLM_MODEL} not pulled",
            }
        return {"ready": False, "model": config.LLM_MODEL, "detail": f"http {resp.status_code}"}
    except Exception as e:  # noqa: BLE001 - 探活失败即视为未就绪
        return {"ready": False, "model": config.LLM_MODEL, "detail": f"unreachable: {e}"}


def ollama_generate(prompt: str, *, temperature: float = 0.3) -> str:
    """调用 Ollama 生成文本。M5 正式接入; M0 模型未下载时抛异常由上层降级。"""
    try:
        resp = httpx.post(
            f"{config.OLLAMA_BASE_URL}/api/generate",
            json={"model": config.LLM_MODEL, "prompt": prompt, "stream": False, "options": {"temperature": temperature}},
            timeout=_GEN_TIMEOUT,
        )
        resp.raise_for_status()
        return resp.json().get("response", "").strip()
    except Exception as e:  # noqa: BLE001
        log.warning("ollama_generate failed: %s", e)
        raise


def ollama_chat(messages: list[dict], *, temperature: float | None = None,
                timeout: float = 120.0) -> str:
    """多轮/带 system 指令的对话式生成(规格书 8.4 的三套 Prompt 均依赖 system 角色)。

    :param messages: [{"role": "system"|"user"|"assistant", "content": str}, ...]
    :return: 助手回复文本; 失败抛异常, 由上层降级
    """
    if temperature is None:
        temperature = config.LLM_TEMPERATURE
    try:
        resp = httpx.post(
            f"{config.OLLAMA_BASE_URL}/api/chat",
            json={
                "model": config.LLM_MODEL,
                "messages": messages,
                "stream": False,
                "options": {"temperature": temperature},
            },
            timeout=timeout,
        )
        resp.raise_for_status()
        return resp.json().get("message", {}).get("content", "").strip()
    except Exception as e:  # noqa: BLE001
        log.warning("ollama_chat failed: %s", e)
        raise


def ollama_embed_batch(texts: list[str]) -> list[list[float]]:
    """批量向量化。优先 /api/embed(单次多文本, 比逐条快一个数量级), 失败回退逐条。

    nomic-embed-text 官方建议给查询/文档加不同前缀, 前缀在调用方(caller)处理。
    """
    if not texts:
        return []
    try:
        resp = httpx.post(
            f"{config.OLLAMA_BASE_URL}/api/embed",
            json={"model": config.EMBED_MODEL, "input": texts},
            timeout=_GEN_TIMEOUT,
        )
        resp.raise_for_status()
        data = resp.json().get("embeddings") or []
        if len(data) == len(texts):
            return data
        log.warning("embed batch size mismatch (%d/%d), fallback", len(data), len(texts))
    except Exception as e:  # noqa: BLE001
        log.warning("ollama_embed_batch failed: %s, fallback to single", e)
    return [ollama_embed(t) for t in texts]


def ollama_embed(text: str) -> list[float]:
    """单条向量化(/api/embeddings)。作为 ollama_embed_batch 的回退通道。"""
    resp = httpx.post(
        f"{config.OLLAMA_BASE_URL}/api/embeddings",
        json={"model": config.EMBED_MODEL, "prompt": text},
        timeout=_GEN_TIMEOUT,
    )
    resp.raise_for_status()
    return resp.json().get("embedding", [])


# ---------------------------------------------------------------- 就绪状态缓存

_ready_cache: dict = {"checked_at": 0.0, "ready": False}


def is_ready(force: bool = False, ttl: float = 30.0) -> bool:
    """带 TTL 缓存的就绪探测。

    AI 未就绪时三个接口都要走降级, 每次现探活会白白增加 3s 超时等待,
    故缓存 ttl 秒; force=True 用于 /health 等需要实时状态的场景。
    """
    import time

    now = time.time()
    if force or now - _ready_cache["checked_at"] > ttl:
        # 两个模型都要在: 只拉了 LLM 没拉 embed, RAG 依然跑不起来
        info = ollama_health()
        models = info.get("availableModels") or []
        missing = [m for m in (config.LLM_MODEL, config.EMBED_MODEL) if not _satisfied(m, models)]
        if missing:
            log.info("models not ready, missing: %s", missing)
        _ready_cache["ready"] = not missing
        _ready_cache["missing"] = missing
        _ready_cache["checked_at"] = now
    return _ready_cache["ready"]


def missing_models() -> list[str]:
    """返回尚未拉取的模型名(供 /health 与降级文案提示)。"""
    if not _ready_cache.get("checked_at"):
        is_ready()
    return list(_ready_cache.get("missing") or [])
