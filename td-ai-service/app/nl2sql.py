"""NL2SQL 自然语言查数(规格书 8.3 A2).

链路: 生成 SQL -> 安全校验(sql_guard) -> 只读账号执行 -> LLM 解读 -> 三段式返回。
执行用 `tds_ro`(仅 SELECT 权限) + MySQL 8 的 MAX_EXECUTION_TIME hint 双重兜底:
即使校验器被绕过, 数据库层也写不进去、也拖不垮。
"""
from __future__ import annotations

import logging
import time
from decimal import Decimal

import pymysql

from . import config, prompts
from .ollama_client import is_ready, missing_models, ollama_chat, ollama_generate
from .sql_guard import validate, with_timeout_hint

log = logging.getLogger("tds-ai")

_UNSUPPORTED = "该问题暂不支持查询，请换一种问法。"
_NOT_READY = "AI 模型尚未就绪，暂时无法查数，请稍后再试。"


# ---------------------------------------------------------------- SQL 生成

def generate_sql(question: str) -> str:
    """让 LLM 生成 SQL。temperature 取 0: 查数要求确定性, 不要创造性。"""
    return ollama_generate(prompts.build_nl2sql_prompt(question), temperature=0.0)


# ---------------------------------------------------------------- 只读执行

def _normalize(v):
    """pymysql 返回的 Decimal/date 等类型转 JSON 友好值。"""
    if v is None or isinstance(v, (str, int, float, bool)):
        return v
    if isinstance(v, Decimal):
        # 金额保留 2 位小数; 其余(如 COUNT)转数值
        return float(v)
    return str(v)


def execute_readonly(sql: str) -> tuple[list[str], list[list]]:
    """用只读账号执行, 返回 (列名, 行数据)。

    超时由 MySQL 服务端通过 hint 强制终止(5000ms), 避免慢查询拖死 AI 服务。
    """
    conn = pymysql.connect(
        host=config.MYSQL_HOST,
        port=config.MYSQL_PORT,
        user=config.MYSQL_USER,
        password=config.MYSQL_PASSWORD,
        database=config.MYSQL_DB,
        charset="utf8mb4",
        connect_timeout=5,
    )
    try:
        with conn.cursor() as cur:
            cur.execute(with_timeout_hint(sql))
            columns = [d[0] for d in (cur.description or [])]
            rows = [[_normalize(v) for v in row] for row in cur.fetchall()]
        return columns, rows
    finally:
        conn.close()


# ---------------------------------------------------------------- 结果解读

def interpret(question: str, sql: str, columns: list[str], rows: list[list]) -> str:
    """让 LLM 用中文解读查询结果。失败不影响主流程(表格数据已经拿到了)。"""
    try:
        return ollama_chat(prompts.build_interpret_messages(question, sql, columns, rows))
    except Exception as e:  # noqa: BLE001
        log.warning("interpret failed: %s", e)
        return f"查询完成，共返回 {len(rows)} 行数据。"


# ---------------------------------------------------------------- 主流程

def run(question: str) -> dict:
    """端到端执行一次问数。任何失败都不抛异常, 统一在返回值里体现。

    :return: {sql, columns, rows, answer, valid, errorMsg, costMs, rowCount}
    """
    t0 = time.time()
    base = {"sql": "", "columns": [], "rows": [], "answer": "", "valid": False,
            "errorMsg": "", "rowCount": 0, "costMs": 0}

    if not is_ready():
        return {**base, "answer": _NOT_READY, "errorMsg": f"missing models: {missing_models()}",
                "costMs": int((time.time() - t0) * 1000)}

    # 1) 生成
    try:
        raw = generate_sql(question)
    except Exception as e:  # noqa: BLE001
        log.warning("sql generate failed: %s", e)
        return {**base, "answer": _NOT_READY, "errorMsg": f"generate failed: {e}",
                "costMs": int((time.time() - t0) * 1000)}
    if not raw:
        return {**base, "answer": _UNSUPPORTED, "errorMsg": "empty generation",
                "costMs": int((time.time() - t0) * 1000)}

    # 2) 安全校验(规则1~6)
    g = validate(raw)
    if not g.ok:
        log.warning("sql rejected: %s | raw=%s", g.error, raw[:200])
        return {**base, "sql": raw.strip()[:1000], "answer": _UNSUPPORTED, "errorMsg": g.error,
                "costMs": int((time.time() - t0) * 1000)}

    # 3) 只读执行
    try:
        columns, rows = execute_readonly(g.sql)
    except Exception as e:  # noqa: BLE001
        log.warning("sql exec failed: %s | sql=%s", e, g.sql)
        return {**base, "sql": g.sql, "answer": "查询执行失败，请调整问法后重试。",
                "errorMsg": f"exec failed: {e}", "costMs": int((time.time() - t0) * 1000)}

    # 4) 解读
    answer = ""
    if rows:
        answer = interpret(question, g.sql, columns, rows)
    else:
        answer = "查询完成，当前条件下没有匹配的数据。"

    return {
        "sql": g.sql,
        "columns": columns,
        "rows": rows,
        "answer": answer,
        "valid": True,
        "errorMsg": "",
        "rowCount": len(rows),
        "costMs": int((time.time() - t0) * 1000),
    }
