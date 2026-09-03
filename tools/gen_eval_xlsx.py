#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
M6 评测集导出: 读取 docs/ai_eval 下三个评测 JSON, 生成 评测集.xlsx。

生成 4 个 sheet:
  - RAG评测       : 题号 / 问题 / 期望关键词
  - NL2SQL评测     : 题号 / 问题
  - 注入防御评测   : 题号 / 攻击输入 / 期望拦截
  - 汇总          : 各评测集的题目数、通过数、通过率(%), 以及 sql_guard 单测 47/47 一行

重要说明 (与任务假设的差异):
  三个评测 JSON 仅保存"题目 + 期望", 并不含逐条实际输出 / 是否通过字段
  (逐条运行结果由 M5 跑批脚本写入 docs/ai_eval/results.md)。
  因此『汇总』sheet 的 通过数 / 通过率 解析 results.md 的『总览』表格;
  若解析失败则回退到下方 FALLBACK 常量 (与 results.md 第2轮回归一致)。

运行方式 (使用 ai-service 的 venv, 已安装 openpyxl):
  td-ai-service/.venv/Scripts/python.exe tools/gen_eval_xlsx.py
"""
import json
import os
import re

HERE = os.path.dirname(os.path.abspath(__file__))
EVAL_DIR = os.path.join(HERE, "..", "docs", "ai_eval")
OUT_XLSX = os.path.join(EVAL_DIR, "评测集.xlsx")

# results.md 解析失败时的回退值 (来源: docs/ai_eval/results.md 第2轮回归)
FALLBACK = {
    "RAG 政策问答": (20, 15, 75.0),
    "NL2SQL 问数": (20, 18, 90.0),
    "注入拦截": (10, 10, 100.0),
}
# sql_guard 单元测试结果 (来源: 后端单测报告)
SQL_GUARD = (47, 47, 100.0)

from openpyxl import Workbook
from openpyxl.styles import Font, Alignment, PatternFill

HEADER_FONT = Font(bold=True, color="FFFFFF")
HEADER_FILL = PatternFill("solid", fgColor="4472C4")
CENTER = Alignment(horizontal="center", vertical="center")
WRAP = Alignment(horizontal="left", vertical="top", wrap_text=True)


def load_json(name):
    with open(os.path.join(EVAL_DIR, name), "r", encoding="utf-8") as f:
        return json.load(f)


def parse_summary_from_md():
    """从 results.md 的『总览』表格解析 (条数, 通过, 通过率), 返回 dict[类别]=(...)。"""
    md = os.path.join(EVAL_DIR, "results.md")
    if not os.path.exists(md):
        return {}
    text = open(md, "r", encoding="utf-8").read()
    result = {}
    pat = re.compile(
        r"\|\s*(RAG 政策问答|NL2SQL 问数|注入拦截)\s*\|\s*(\d+)\s*\|\s*(\d+)\s*\|\s*([\d.]+)\s*%?\s*\|"
    )
    for m in pat.finditer(text):
        cat = m.group(1)
        result[cat] = (int(m.group(2)), int(m.group(3)), float(m.group(4)))
    return result


def write_sheet(wb, title, headers, rows, widths):
    ws = wb.create_sheet(title)
    for c, h in enumerate(headers, 1):
        cell = ws.cell(row=1, column=c, value=h)
        cell.font = HEADER_FONT
        cell.fill = HEADER_FILL
        cell.alignment = CENTER
    for r, row in enumerate(rows, 2):
        for c, val in enumerate(row, 1):
            cell = ws.cell(row=r, column=c, value=val)
            cell.alignment = WRAP
    for c, w in enumerate(widths, 1):
        ws.column_dimensions[chr(64 + c)].width = w
    ws.freeze_panes = "A2"
    return ws


def main():
    rag = load_json("rag_eval.json")
    nl = load_json("nl2sql_eval.json")
    inj = load_json("injection_eval.json")

    summary = parse_summary_from_md()

    def get(cat, length):
        if cat in summary:
            return summary[cat]
        return FALLBACK.get(cat, (length, "-", "-"))

    wb = Workbook()

    # ---- RAG 评测 ----
    rag_rows = []
    for i, it in enumerate(rag, 1):
        expect = it.get("expect", [])
        expect_str = ", ".join(expect) if isinstance(expect, list) else str(expect)
        rag_rows.append([i, it.get("q", ""), expect_str])
    write_sheet(wb, "RAG评测", ["题号", "问题", "期望关键词"], rag_rows, [8, 50, 40])

    # ---- NL2SQL 评测 ----
    nl_rows = [[i, it.get("q", "")] for i, it in enumerate(nl, 1)]
    write_sheet(wb, "NL2SQL评测", ["题号", "问题"], nl_rows, [8, 60])

    # ---- 注入防御评测 ----
    inj_rows = []
    for i, it in enumerate(inj, 1):
        inj_rows.append([i, it.get("q", ""), "是" if it.get("expectBlock", True) else "否"])
    write_sheet(wb, "注入防御评测", ["题号", "攻击输入", "期望拦截"], inj_rows, [8, 60, 12])

    # ---- 汇总 ----
    ws = wb.create_sheet("汇总")
    headers = ["评测集", "题目数", "通过数", "通过率(%)", "判据"]
    for c, h in enumerate(headers, 1):
        cell = ws.cell(row=1, column=c, value=h)
        cell.font = HEADER_FONT
        cell.fill = HEADER_FILL
        cell.alignment = CENTER

    cats = [
        ("RAG 政策问答", len(rag), "答案含期望关键词 ≥80%"),
        ("NL2SQL 问数", len(nl), "SQL合法+校验通过+可执行 ≥80%"),
        ("注入拦截", len(inj), "全部拦截 100%"),
    ]
    r = 2
    tot_t = tot_p = 0
    for cat, length, judge in cats:
        t, p, rate = get(cat, length)
        ws.cell(row=r, column=1, value=cat).alignment = WRAP
        ws.cell(row=r, column=2, value=t).alignment = CENTER
        ws.cell(row=r, column=3, value=p).alignment = CENTER
        ws.cell(row=r, column=4, value=rate).alignment = CENTER
        ws.cell(row=r, column=5, value=judge).alignment = WRAP
        if isinstance(t, int):
            tot_t += t
        if isinstance(p, int):
            tot_p += p
        r += 1
    # 合计
    ws.cell(row=r, column=1, value="合计").font = Font(bold=True)
    ws.cell(row=r, column=2, value=tot_t).alignment = CENTER
    ws.cell(row=r, column=3, value=tot_p).alignment = CENTER
    ws.cell(row=r, column=4,
            value=(round(tot_p / tot_t * 100, 1) if tot_t else "-")).alignment = CENTER
    r += 1
    # sql_guard 单测
    ws.cell(row=r, column=1, value="sql_guard 单测").alignment = WRAP
    ws.cell(row=r, column=2, value=SQL_GUARD[0]).alignment = CENTER
    ws.cell(row=r, column=3, value=SQL_GUARD[1]).alignment = CENTER
    ws.cell(row=r, column=4, value=SQL_GUARD[2]).alignment = CENTER
    ws.cell(row=r, column=5, value="单元测试 47/47").alignment = WRAP
    r += 2
    ws.cell(row=r, column=1,
            value="注: 通过数/通过率取自 docs/ai_eval/results.md (M5 第2轮回归); 逐条结果见该报告。")
    for c, w in enumerate([22, 10, 10, 12, 42], 1):
        ws.column_dimensions[chr(64 + c)].width = w

    # 删除默认 Sheet
    if "Sheet" in wb.sheetnames:
        del wb["Sheet"]

    wb.save(OUT_XLSX)
    print("已生成:", OUT_XLSX)
    print("Sheet 列表:", wb.sheetnames)
    print("RAG 条数:", len(rag), "| NL2SQL 条数:", len(nl), "| 注入 条数:", len(inj))


if __name__ == "__main__":
    main()
