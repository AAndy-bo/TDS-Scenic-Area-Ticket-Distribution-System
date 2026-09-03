"""AI 销售分析报告生成(规格书 8.3 A3).

LLM **不直连数据库**: 统计数字全部由 Java 侧 ReportService 聚合后以 JSON 传入,
Prompt 里硬性要求"不得编造数字", 报告与统计快照一并落库(ai_analysis_report.stat_data),
便于论文里做"报告数字与统计 JSON 一致率"的人工比对。
"""
from __future__ import annotations

import logging
import time

from . import prompts
from .ollama_client import is_ready, missing_models, ollama_chat

log = logging.getLogger("tds-ai")

# 报告 800~1200 字, 7b 模型生成较慢, 超时放宽
_REPORT_TIMEOUT = 240.0

_NOT_READY_MD = (
    "> **AI 模型尚未就绪**，无法生成分析报告。\n\n"
    "统计口径数据已正常聚合（见下方数据表），请先拉取模型后重试。\n"
)


def generate(stat_json: dict, range_start: str, range_end: str, dimension: str) -> dict:
    """生成 Markdown 分析报告。

    :return: {"reportMarkdown": str, "degraded": bool, "costMs": int}
    """
    t0 = time.time()
    cost = lambda: int((time.time() - t0) * 1000)  # noqa: E731

    if not is_ready():
        return {"reportMarkdown": _NOT_READY_MD + f"\n> 缺少模型：{'、'.join(missing_models())}",
                "degraded": True, "costMs": cost()}

    messages = prompts.build_analysis_messages(stat_json, range_start, range_end, dimension)
    try:
        report = ollama_chat(messages, timeout=_REPORT_TIMEOUT)
    except Exception as e:  # noqa: BLE001
        log.warning("report generate failed: %s", e)
        return {"reportMarkdown": "报告生成失败，请稍后重试。", "degraded": True, "costMs": cost()}

    if not report or len(report) < 50:      # 太短说明模型没按结构输出
        return {"reportMarkdown": "报告生成异常（内容过短），请重试。", "degraded": True,
                "costMs": cost()}

    return {"reportMarkdown": report, "degraded": False, "costMs": cost()}
