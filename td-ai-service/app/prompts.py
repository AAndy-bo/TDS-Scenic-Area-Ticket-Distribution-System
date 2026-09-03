"""Prompt 模板(规格书 8.4).

三条能力各一套模板, 集中在本文件便于评测时统一调参(规格书 14: 模型名/top_k/阈值可配置)。
Ollama /api/chat 支持 system 角色, 指令遵循明显好于把 system 拼进 user, 故统一用 messages 结构。
"""
from __future__ import annotations

import json
from datetime import date

from . import config
from .schemas import FEW_SHOTS, TABLE_DDL_HINT

# ---------------------------------------------------------------- A1 RAG 客服

_RAG_SYSTEM = """你是"{spot}门票分销系统"的智能客服，只回答与景区门票、购票、退改规则、使用规则相关的问题。请严格依据下面提供的【参考政策】回答：
1. 只使用参考政策中的信息，不要编造政策条款；
2. 回答用简体中文、分点陈述、控制在200字以内；
3. 若参考政策不足以回答，明确说"抱歉，暂未找到相关政策，建议联系运营人员处理"；
4. 涉及具体订单的退款申请，引导用户到"我的订单-申请退款"操作。
5. 回答必须严格基于上方【参考政策】原文，不得根据常识推断或补充政策未写明的内容；参考政策中出现的具体数值、比例、时间必须原样引用，不得修改；当多条片段规则冲突时，以与问题最直接相关的片段为准并注明适用条件；

【参考政策】
{chunks}"""

_RAG_NO_HIT = ("抱歉，暂未找到相关政策，建议联系运营人员处理。"
               "（如您想咨询具体订单的退改，可前往「我的订单-申请退款」提交申请。）")


def build_rag_messages(question: str, chunks: list[dict]) -> list[dict]:
    """chunks: [{docTitle, chunkIndex, score, content}] 已按 score 降序."""
    if not chunks:
        # 无命中片段时不调 LLM, 直接兜底(规格书 8.3 流程: 未命中 → 兜底话术)
        return []
    lines = []
    for i, c in enumerate(chunks, start=1):
        title = c.get("docTitle") or "政策文档"
        lines.append(f"[来源{i}:{title}]\n{c.get('content','').strip()}")
    system = _RAG_SYSTEM.format(spot=config.SPOT_NAME or "本", chunks="\n\n".join(lines))
    return [
        {"role": "system", "content": system},
        {"role": "user", "content": question},
    ]


def rag_fallback_answer() -> str:
    return _RAG_NO_HIT


# ---------------------------------------------------------------- A2 NL2SQL

_NL2SQL_SYSTEM = """你是SQL生成器。根据表结构将用户问题转换为一条 MySQL 查询语句。
规则：
1. 只能输出一条 SELECT 语句，不要输出任何解释、不要 Markdown 代码块围栏；
2. 必须带 LIMIT，最大200；
3. 金额用 SUM(...)，计数用 COUNT(*)，分组统计后要 ORDER BY 排序列；
4. 只能使用下面列出的表和列，禁止 JOIN 不在清单中的表；
5. 只有带 deleted 字段的表才需要在 WHERE 中加 deleted=0；有 deleted 的表：distribution_order、ticket_product、scenic_spot、channel；order_item、ticket_code、ticket_stock、settlement_bill 没有 deleted 字段，禁止为它们加 deleted=0；
6. 统计销售/订单时，有效订单条件固定为 status IN (1,2,3)（已出票/部分核销/已完成）；
7. 日期用 'YYYY-MM-DD' 字符串比较，时间区间一律左闭右开（>= 起始 AND < 结束+1天）。

今天日期：{today}

表结构（白名单）：
{schema}
"""

_NL2SQL_FEWSHOT_TAIL = """
现在请生成 SQL。
问题：{question}
SQL："""


def build_nl2sql_prompt(question: str) -> str:
    shots = "\n".join(f"问题：{q}\nSQL：{s}" for q, s in FEW_SHOTS)
    system = _NL2SQL_SYSTEM.format(today=date.today().isoformat(), schema=TABLE_DDL_HINT.strip())
    return system + "\n以下是示例：\n" + shots + _NL2SQL_FEWSHOT_TAIL.format(question=question)


# ---------------------------------------------------------------- A3 分析报告

_ANALYSIS_SYSTEM = """你是景区票务运营分析专家，基于给定的统计数据输出Markdown分析报告，结构固定为：
一、核心指标概览
二、趋势与结构分析
三、异常与可能原因
四、行动建议（3条以内、可执行）

要求：
1. 只使用给定数据，不得编造数字，引用数字需与数据一致；
2. 全文 800~1200 字，用中文，Markdown 语法（二级标题 + 要点列表 + 必要时表格）；
3. "行动建议"必须结合数据给出具体动作（如"对 X 渠道追加 Y 库存"），不要空话；
4. 数据不足以支撑结论时，如实说明"数据不足"。"""


def build_analysis_messages(stat_json: dict, range_start: str, range_end: str,
                            dimension: str) -> list[dict]:
    dim_cn = {"channel": "渠道", "product": "产品", "date": "日期"}.get(dimension, dimension)
    user = (f"统计范围: {range_start}~{range_end}, 维度: {dim_cn}\n"
            f"统计数据JSON: {json.dumps(stat_json, ensure_ascii=False)}")
    return [
        {"role": "system", "content": _ANALYSIS_SYSTEM},
        {"role": "user", "content": user},
    ]


# ---------------------------------------------------------------- 数据解读(NL2SQL 结果)

_INTERPRET_SYSTEM = """你是数据分析助手。下面是用户的问题、为回答该问题执行的SQL以及查询结果。
请用简体中文写 3 句话以内的解读，必须包含结果中的关键数字（金额保留2位小数，数量加单位）。
不要复述SQL，不要编造结果里没有的数字。"""


def build_interpret_messages(question: str, sql: str, columns: list[str],
                             rows: list[list]) -> list[dict]:
    # 只喂前 30 行, 防止 prompt 过长拖慢 7b 模型
    sample = rows[:30]
    table = "\n".join(
        " | ".join("" if v is None else str(v) for v in row) for row in sample
    )
    user = (f"问题：{question}\nSQL：{sql}\n列名：{' | '.join(columns)}\n"
            f"结果（共{len(rows)}行，最多展示30行）：\n{table}")
    return [
        {"role": "system", "content": _INTERPRET_SYSTEM},
        {"role": "user", "content": user},
    ]
