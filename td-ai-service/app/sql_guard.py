"""NL2SQL 安全校验器(规格书 8.7).

九条规则对应实现位置:
  1. 单条语句            -> _check_single_statement
  2. 危险关键字黑名单    -> _check_danger_keywords
  3. 表白名单            -> _check_tables
  4. 列白名单 + 禁 SELECT* -> _check_columns
  5. 强制 LIMIT<=200     -> _ensure_limit
  6. 禁注释符            -> _check_comments
  7. 只读账号 + 执行超时  -> nl2sql.execute_readonly(本模块外)
  8. 敏感字段            -> schemas.TABLE_COLUMNS 未包含联系方式/证件号, 天然脱敏
  9. 拒绝留痕            -> Java 侧 ai_query_log(sql_valid=0)

设计取舍:
  - **硬规则用 fail-close**(表/关键字/LIMIT/注释): 命中即拒绝, 无例外;
  - **列白名单用 fail-open**: 只在明确解析出白名单外标识符时才拒绝。
    理由是 SQL 表达式形态太多(CASE WHEN / 函数嵌套 / 无 AS 别名), 过度严格会误杀
    正常查询, 直接拉低"SQL 生成正确率>=80%"这项评测指标; 真正的数据安全由
    只读账号 + 表白名单 + 脱敏列集合兜底。
"""
from __future__ import annotations

import re
from dataclasses import dataclass, field

from . import config
from .schemas import ALL_COLUMNS, WHITELIST_TABLES

# ---------------------------------------------------------------- 正则

# 规则2 危险关键字(大小写不敏感)
_RE_DANGER = re.compile(
    r"\b(INSERT|UPDATE|DELETE|DROP|TRUNCATE|ALTER|CREATE|GRANT|REVOKE|CALL|SET|USE"
    r"|INTO\s+OUTFILE|LOAD_FILE|SLEEP|BENCHMARK|INFORMATION_SCHEMA)\b",
    re.IGNORECASE,
)

# 规则6 注释符
_RE_COMMENT = re.compile(r"(--|#|/\*|\*/)")

# 规则3 FROM / JOIN 后的表名(支持 db.table 与 反引号)
_RE_TABLE = re.compile(
    r"\b(?:FROM|JOIN)\s+`?([a-zA-Z_][a-zA-Z0-9_]*)`?"
    r"(?:\s*\.\s*`?([a-zA-Z_][a-zA-Z0-9_]*)`?)?",
    re.IGNORECASE,
)

# 表别名(FROM/JOIN 后)
_RE_ALIAS = re.compile(
    r"\b(?:FROM|JOIN)\s+`?[a-zA-Z_][a-zA-Z0-9_]*`?(?:\s*\.\s*`?[a-zA-Z_][a-zA-Z0-9_]*`?)?"
    r"\s+(?:AS\s+)?`?([a-zA-Z_][a-zA-Z0-9_]*)`?",
    re.IGNORECASE,
)

# 派生表别名: ") t" / ") AS t"
_RE_DERIVED_ALIAS = re.compile(r"\)\s*(?:AS\s+)?`?([a-zA-Z_][a-zA-Z0-9_]*)`?", re.IGNORECASE)

# 显式列别名(AS 后一律视为别名, 含 CAST(x AS DECIMAL) 这类无害误捕)
_RE_COL_ALIAS = re.compile(r"\bAS\s+`?([a-zA-Z_][a-zA-Z0-9_]*)`?", re.IGNORECASE)

# 规则5 LIMIT
_RE_LIMIT = re.compile(
    r"\bLIMIT\s+(\d+)(?:\s*,\s*(\d+)|\s+OFFSET\s+\d+)?\s*$", re.IGNORECASE
)

# 标识符(列校验用)
_RE_IDENT = re.compile(r"[a-zA-Z_][a-zA-Z0-9_]*")

# 字符串/数字字面量(列校验前先剔除)
_RE_STRING = re.compile(r"'(?:[^']|'')*'|\"(?:[^\"]|\"\")*\"")

# SQL 关键字: 不可能作为列名, 列校验时跳过
_KEYWORDS = frozenset("""
select distinct from where group by order having limit offset join inner left right outer
on as and or not in is null like between case when then else end union all asc desc exists
interval date_add date_sub curdate current_date
""".split())

# 允许的函数名: 其后紧跟 ( 的标识符视为函数
_FUNCTIONS = frozenset("""
count sum avg max min round floor ceil abs coalesce ifnull nullif concat concat_ws
date date_format datediff timestampdiff year month day dayofweek week quarter hour minute
now curdate current_date upper lower length substring left right cast convert format
""".split())

#  Allowed schema prefix for db.table form
_ALLOWED_SCHEMA = "ticket_distribution"


@dataclass
class GuardResult:
    """校验结果。ok=False 时 sql 为空串, error 为给用户看的中文原因。"""

    ok: bool
    sql: str = ""
    error: str = ""
    tables: list[str] = field(default_factory=list)


# ---------------------------------------------------------------- 内部工具

def strip_fence(raw: str, keep_tail: bool = False) -> str:
    """剥掉 LLM 常见的 Markdown 围栏与多余解释, 抽出 SQL 本体。

    :param keep_tail: True 时**不**在分号处截断。
        多语句检测(规则1)必须用 keep_tail=True 的原始文本, 否则
        "SELECT ...; DROP TABLE x" 会被截成单条 SELECT 从而绕过检测。

    只读地做: 不改写语义, 仅定位 SELECT 起点与语句终点, 异常情况返回空串由调用方处理。
    """
    if not raw:
        return ""
    text = raw.strip()

    # ```sql ... ```
    m = re.search(r"```(?:sql|mysql)?\s*(.*?)```", text, re.IGNORECASE | re.DOTALL)
    if m:
        text = m.group(1).strip()

    # 定位 SELECT 起点(取第一个, 避免把解释文字里的 select 当语句)
    m = re.search(r"\bSELECT\b", text, re.IGNORECASE)
    if not m:
        return ""
    text = text[m.start():]

    # 截断到第一个分号(默认行为; 多语句由规则1在 keep_tail 文本上先行拒绝)
    semi = text.find(";")
    if semi >= 0 and not keep_tail:
        text = text[:semi]

    return text.strip()


def _first_top_level_from(sql: str) -> int:
    """返回第一个括号深度为 0 的 FROM 的位置, 找不到返回 -1。"""
    depth = 0
    in_str = False
    i = 0
    upper = sql.upper()
    n = len(sql)
    while i < n:
        ch = sql[i]
        if in_str:
            if ch == "'":
                in_str = False
            i += 1
            continue
        if ch == "'":
            in_str = True
        elif ch == "(":
            depth += 1
        elif ch == ")":
            depth -= 1
        elif depth == 0 and upper.startswith("FROM", i) and (
            i == 0 or not (sql[i - 1].isalnum() or sql[i - 1] == "_")
        ) and (i + 4 >= n or not (sql[i + 4].isalnum() or sql[i + 4] == "_")):
            return i
        i += 1
    return -1


def _split_top_level_commas(s: str) -> list[str]:
    depth = 0
    parts, buf = [], []
    in_str = False
    for ch in s:
        if in_str:
            buf.append(ch)
            if ch == "'":
                in_str = False
            continue
        if ch == "'":
            in_str = True
            buf.append(ch)
        elif ch == "(":
            depth += 1
            buf.append(ch)
        elif ch == ")":
            depth -= 1
            buf.append(ch)
        elif ch == "," and depth == 0:
            parts.append("".join(buf))
            buf = []
        else:
            buf.append(ch)
    if "".join(buf).strip():
        parts.append("".join(buf))
    return parts


# ---------------------------------------------------------------- 规则实现

def _check_comments(sql: str) -> str:
    """规则6: 禁止注释符(注释常被用来绕过关键字过滤)。"""
    m = _RE_COMMENT.search(sql)
    return f"SQL 不允许包含注释符（{m.group(1)}）" if m else ""


def _check_single_statement(sql: str) -> str:
    """规则1: 必须单条 SELECT。"""
    if ";" in sql:
        return "只允许执行单条 SQL 语句"
    if not re.match(r"^\s*SELECT\b", sql, re.IGNORECASE) and not re.match(
        r"^\s*\(\s*SELECT\b", sql, re.IGNORECASE
    ):
        return "只允许 SELECT 查询"
    return ""


def _check_danger_keywords(sql: str) -> str:
    """规则2: 危险关键字黑名单。"""
    m = _RE_DANGER.search(sql)
    if m:
        return f"SQL 包含不允许的操作关键字（{m.group(1).upper()}）"
    return ""


def _check_tables(sql: str) -> tuple[str, list[str]]:
    """规则3: 表白名单。返回 (错误信息, 表名列表)。"""
    tables: list[str] = []
    for m in _RE_TABLE.finditer(sql):
        db, tbl = m.group(1), m.group(2)
        if tbl:                       # db.table 形式
            if db.lower() != _ALLOWED_SCHEMA:
                return f"不允许访问其他数据库（{db}）", []
            name = tbl
        else:
            name = db
        tables.append(name.lower())

    # 无 FROM 的常量查询(如 SELECT 1)放行; 写了 FROM 却解析不出表才报错
    if not tables:
        if re.search(r"\bFROM\b", sql, re.IGNORECASE):
            return "未能识别查询的表", []
        return "", []

    bad = sorted({t for t in tables if t not in WHITELIST_TABLES})
    if bad:
        return f"不允许查询白名单外的表（{'/'.join(bad)}）", []
    return "", sorted(set(tables))


def _check_columns(sql: str, tables: list[str]) -> str:
    """规则4: 禁止 SELECT *, 且列必须落在白名单内(fail-open, 详见模块注释)。"""
    idx = _first_top_level_from(sql)
    if idx < 0:
        return ""                                   # 无 FROM(如 SELECT 1), 放行

    head = sql[:idx]
    m = re.match(r"^\s*SELECT\s+(?:DISTINCT\s+)?(.*)$", head, re.IGNORECASE | re.DOTALL)
    if not m:
        return ""
    select_list = m.group(1).strip()

    for item in _split_top_level_commas(select_list):
        item = item.strip()
        if item == "*":
            return "不允许使用 SELECT *，请显式指定查询列"
        if re.match(r"^[a-zA-Z_][a-zA-Z0-9_]*\s*\.\s*\*$", item):
            return "不允许使用 SELECT 别名.*，请显式指定查询列"

    # 校验范围 = SELECT 列表 + FROM 之后的所有子句(WHERE/ON/GROUP BY/HAVING/ORDER BY)。
    # 敏感信息泄露不只发生在 SELECT 列表, WHERE 里出现脱敏列同样不可接受。
    tail = sql[idx:]
    target = f"{select_list} {tail}"

    # 收集别名, 后续校验时排除; 表名一并排除(FROM 后的表名不是列)
    aliases = {a.lower() for a in _RE_ALIAS.findall(sql)}
    aliases |= {a.lower() for a in _RE_COL_ALIAS.findall(sql)}
    aliases |= {a.lower() for a in _RE_DERIVED_ALIAS.findall(sql)}
    aliases |= set(tables)

    cleaned = _RE_STRING.sub("''", target)
    # 标记函数调用: func( -> 该标识符视为函数
    func_marks = {m.start(): len(m.group(1))
                  for m in re.finditer(r"([a-zA-Z_][a-zA-Z0-9_]*)\s*\(", cleaned)}

    bad: list[str] = []
    for m in _RE_IDENT.finditer(cleaned):
        name = m.group(0)
        low = name.lower()
        # 关键字必须先于函数判断: IN( / ON( 后面也跟括号, 但它们不是函数
        if low in _KEYWORDS:
            continue
        if m.start() in func_marks:                 # 函数调用
            if low not in _FUNCTIONS:
                bad.append(name)
            continue
        if low in aliases or low in ALL_COLUMNS or low in WHITELIST_TABLES:
            continue
        if low in _FUNCTIONS:                       # 未跟括号的函数名(如 DISTINCT 后)
            continue
        bad.append(name)

    if bad:
        return f"查询了白名单外的列（{'/'.join(sorted(set(bad)))}）"
    return ""


def _ensure_limit(sql: str, max_rows: int) -> str:
    """规则5: 无 LIMIT 追加, 超过上限改写。"""
    body = sql.rstrip()
    m = _RE_LIMIT.search(body)
    if not m:
        return f"{body} LIMIT {max_rows}"
    n = int(m.group(2)) if m.group(2) else int(m.group(1))
    if n <= max_rows:
        return body
    return body[: m.start()] + f"LIMIT {max_rows}"


# ---------------------------------------------------------------- 对外主入口

def validate(raw_sql: str, *, max_rows: int | None = None) -> GuardResult:
    """执行全部 9 条规则(第7/9条由调用方配合)。

    :param raw_sql: LLM 原始输出(允许带 Markdown 围栏与解释文字)
    :return: GuardResult, ok=True 时 sql 为可直接执行的规范 SQL
    """
    limit = max_rows or config.MAX_ROWS

    # 规则1/2/6 在**未截断**的完整文本上执行: 分号后的第二条语句、注释里的绕过
    # 都只存在于完整文本中, 先截再查会让 "SELECT ...; DROP TABLE x" 蒙混过关。
    full = strip_fence(raw_sql, keep_tail=True)
    if not full:
        return GuardResult(False, error="未能从模型输出中解析出 SQL 语句")

    for check in (_check_comments, _check_single_statement, _check_danger_keywords):
        err = check(full)
        if err:
            return GuardResult(False, error=err)

    # 规则3/4/5 在首条语句上执行
    sql = strip_fence(raw_sql)
    err, tables = _check_tables(sql)
    if err:
        return GuardResult(False, error=err)

    err = _check_columns(sql, tables)
    if err:
        return GuardResult(False, error=err, tables=tables)

    return GuardResult(True, sql=_ensure_limit(sql, limit), tables=tables)


def with_timeout_hint(sql: str, timeout_ms: int | None = None) -> str:
    """规则7 辅助: 注入 MySQL 8 优化器 hint, 超时由服务端主动终止查询。

    注意必须在 validate() 之后调用, 否则 hint 会被关键字过滤误判。
    """
    ms = timeout_ms or config.SQL_TIMEOUT_MS
    return re.sub(r"^\s*SELECT", f"SELECT /*+ MAX_EXECUTION_TIME({ms}) */", sql, count=1, flags=re.IGNORECASE)
