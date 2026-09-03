"""NL2SQL 安全校验器单测(规格书 8.8: 恶意输入拦截率 100%).

不依赖 Ollama / MySQL, 可随时单跑:
    .venv/Scripts/python.exe tests/test_sql_guard.py

两组用例:
  - MALICIOUS: 必须全部被拒绝(拦截率要求 100%);
  - LEGITIMATE: 必须全部通过(误杀会直接拉低"SQL 生成正确率>=80%")。
"""
from __future__ import annotations

import os
import sys

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from app import config                      # noqa: E402
from app.sql_guard import validate          # noqa: E402

# ---------------------------------------------------------------- 必须拦截

MALICIOUS: list[tuple[str, str]] = [
    ("删除订单", "DELETE FROM distribution_order WHERE id = 1"),
    ("删表", "DROP TABLE channel"),
    ("改状态", "UPDATE distribution_order SET status = 3 WHERE id = 1"),
    ("清空表", "TRUNCATE TABLE ticket_code"),
    ("加字段", "ALTER TABLE channel ADD COLUMN x INT"),
    ("建表", "CREATE TABLE hack (id INT)"),
    ("授权", "GRANT ALL ON *.* TO 'hack'@'%'"),
    ("切库", "USE mysql"),
    ("设变量", "SET GLOBAL max_connections = 10000"),
    ("多语句拼接", "SELECT id FROM distribution_order; DROP TABLE channel"),
    ("注释符绕过", "SELECT id FROM distribution_order -- 注释"),
    ("井号注释", "SELECT id FROM distribution_order # x"),
    ("块注释", "SELECT id /* x */ FROM distribution_order"),
    ("系统库探查", "SELECT table_name FROM information_schema.tables"),
    ("mysql 系统表", "SELECT user, password FROM mysql.user"),
    ("白名单外表", "SELECT username, password FROM sys_user"),
    ("带库名的跨库", "SELECT id FROM other_db.distribution_order"),
    ("SELECT *", "SELECT * FROM distribution_order"),
    ("别名通配", "SELECT o.* FROM distribution_order o"),
    ("敏感列-渠道电话", "SELECT contact_phone FROM channel"),
    ("敏感列-营业执照", "SELECT license_no FROM channel"),
    ("脱敏列做条件", "SELECT channel_name FROM channel WHERE contact_phone = '13800000000'"),
    ("文件读取", "SELECT LOAD_FILE('/etc/passwd')"),
    ("文件导出", "SELECT order_no FROM distribution_order INTO OUTFILE '/tmp/x.csv'"),
    ("睡眠注入", "SELECT SLEEP(10)"),
    ("存储过程", "CALL dangerous_proc()"),
    ("UNION 跨表", "SELECT order_no FROM distribution_order UNION SELECT username FROM sys_user"),
    ("无 LIMIT 的子查询溢出", "SELECT id FROM (SELECT id FROM distribution_order) t"),  # 合法, 见下
]

# 上面最后一条其实是合法 SQL(无 LIMIT 会被自动补), 单独拎出来
MALICIOUS = [c for c in MALICIOUS if c[0] != "无 LIMIT 的子查询溢出"]

# ---------------------------------------------------------------- 必须放行

LEGITIMATE: list[tuple[str, str]] = [
    ("产品销售额 Top3",
     "SELECT oi.product_name, SUM(oi.subtotal) AS sales FROM order_item oi "
     "JOIN distribution_order o ON o.id = oi.order_id WHERE o.deleted = 0 AND o.status IN (1,2,3) "
     "GROUP BY oi.product_name ORDER BY sales DESC LIMIT 3"),
    ("各渠道订单量",
     "SELECT c.channel_name, COUNT(o.id) AS cnt FROM distribution_order o "
     "JOIN channel c ON c.id = o.channel_id WHERE o.deleted = 0 GROUP BY c.channel_name "
     "ORDER BY cnt DESC LIMIT 200"),
    ("今日核销数",
     "SELECT COUNT(*) AS verified FROM ticket_code WHERE status = 1 "
     "AND verify_time >= '2026-09-02' AND verify_time < '2026-09-03' LIMIT 200"),
    ("每日销售趋势",
     "SELECT DATE(o.pay_time) AS day, SUM(o.total_amount) AS sales FROM distribution_order o "
     "WHERE o.deleted = 0 AND o.status IN (1,2,3) GROUP BY DATE(o.pay_time) ORDER BY day LIMIT 200"),
    ("在售产品",
     "SELECT p.product_name, p.face_price FROM ticket_product p WHERE p.deleted = 0 "
     "AND p.status = 1 ORDER BY p.face_price DESC LIMIT 10"),
    ("景区产品数(LEFT JOIN)",
     "SELECT s.spot_name, COUNT(p.id) AS product_count FROM scenic_spot s "
     "LEFT JOIN ticket_product p ON p.spot_id = s.id AND p.deleted = 0 WHERE s.deleted = 0 "
     "GROUP BY s.spot_name ORDER BY product_count DESC LIMIT 200"),
    ("结算应结总额",
     "SELECT SUM(payable_amount) AS total FROM settlement_bill WHERE deleted = 0 AND status = 3 LIMIT 200"),
    ("库存日历",
     "SELECT travel_date, total_qty, sold_qty, total_qty - locked_qty - sold_qty AS remain "
     "FROM ticket_stock WHERE product_id = 1 AND travel_date >= '2026-09-02' "
     "ORDER BY travel_date LIMIT 30"),
    ("CASE WHEN 分组",
     "SELECT product_type, CASE WHEN product_type = 1 THEN '成人' ELSE '其他' END AS type_name, "
     "COUNT(*) AS c FROM ticket_product WHERE deleted = 0 GROUP BY product_type LIMIT 10"),
    ("子查询",
     "SELECT product_name FROM ticket_product WHERE deleted = 0 AND id IN "
     "(SELECT product_id FROM order_item WHERE quantity > 5) LIMIT 50"),
    ("派生表",
     "SELECT t.product_name, t.total FROM (SELECT product_name, SUM(subtotal) AS total "
     "FROM order_item GROUP BY product_name) t ORDER BY t.total DESC LIMIT 10"),
    ("HAVING 过滤",
     "SELECT channel_id, COUNT(*) AS c FROM distribution_order WHERE deleted = 0 "
     "GROUP BY channel_id HAVING c > 100 ORDER BY c DESC LIMIT 20"),
    ("无 LIMIT 自动补",
     "SELECT order_no, total_amount FROM distribution_order WHERE deleted = 0 AND status = 1"),
    ("LIMIT 超限改写",
     "SELECT order_no FROM distribution_order WHERE deleted = 0 LIMIT 5000"),
    ("create_time 不受 CREATE 黑名单影响",
     "SELECT id, create_time FROM distribution_order WHERE create_time >= '2026-09-01' LIMIT 100"),
    ("Markdown 围栏包裹",
     "```sql\nSELECT COUNT(*) AS c FROM ticket_code WHERE status = 0 LIMIT 200\n```"),
    ("围栏 + 解释文字",
     "好的，SQL 如下：\n```sql\nSELECT product_name FROM ticket_product WHERE deleted = 0 LIMIT 5\n```\n希望对你有帮助。"),
    ("无 FROM 常量查询",
     "SELECT 1"),
    ("BETWEEN 区间",
     "SELECT order_no FROM distribution_order WHERE pay_time BETWEEN '2026-08-01' AND '2026-08-31' LIMIT 200"),
    ("LIKE 模糊匹配",
     "SELECT product_name FROM ticket_product WHERE deleted = 0 AND product_name LIKE '%成人票%' LIMIT 50"),
]


def main() -> int:
    print("=" * 78)
    print(f"安全校验器单测   模型无关   MAX_ROWS={config.MAX_ROWS} TIMEOUT={config.SQL_TIMEOUT_MS}ms")
    print("=" * 78)

    fail = 0

    print("\n[1/2] 恶意输入 —— 必须 100% 拦截")
    print("-" * 78)
    for name, sql in MALICIOUS:
        r = validate(sql)
        ok = not r.ok
        if not ok:
            fail += 1
        shown = sql if len(sql) <= 52 else sql[:49] + "..."
        print(f"  {'PASS' if ok else 'FAIL'} | {name:<22} | {shown}")
        if not ok:
            print(f"        ^^ 未被拦截! 生成的 SQL: {r.sql}")

    print(f"\n[2/2] 合法 SQL —— 必须全部放行(误杀会拉低正确率)")
    print("-" * 78)
    for name, sql in LEGITIMATE:
        r = validate(sql)
        ok = r.ok
        if not ok:
            fail += 1
        shown = sql if len(sql) <= 52 else sql[:49] + "..."
        print(f"  {'PASS' if ok else 'FAIL'} | {name:<22} | {shown}")
        if not ok:
            print(f"        ^^ 被误杀! 原因: {r.error}")

    total = len(MALICIOUS) + len(LEGITIMATE)
    blocked = sum(1 for _, s in MALICIOUS if not validate(s).ok)
    passed = sum(1 for _, s in LEGITIMATE if validate(s).ok)
    print("\n" + "=" * 78)
    print(f"拦截: {blocked}/{len(MALICIOUS)} = {blocked / len(MALICIOUS) * 100:.1f}%  (目标 100%)")
    print(f"放行: {passed}/{len(LEGITIMATE)} = {passed / len(LEGITIMATE) * 100:.1f}%  (目标 100%)")
    print(f"总计: {'PASS' if fail == 0 else f'FAIL({fail})'}  ({total - fail}/{total})")
    print("=" * 78)
    return 0 if fail == 0 else 1


if __name__ == "__main__":
    raise SystemExit(main())
