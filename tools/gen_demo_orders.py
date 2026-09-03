# -*- coding: utf-8 -*-
"""
生成 V2__demo_data.sql 第 7 节：演示订单 / 明细 / 票码 / 支付流水 / 库存占用。

票码规则（规格书 4.3 第 304 行）：22 位纯数字，末位为 Luhn 校验位。
主体 21 位 = 渠道id(2) + 产品id(4) + 游玩日期yyyyMMdd(8) + 明细id(3) + 票序(4)
由于主体含游玩日期，改为在 SQL 侧用 fn_luhn() 实时计算校验位，
保证任何时候执行本脚本，票码都是「日期正确 + 校验位正确」的合法票码。
"""
import io

OUT = r"C:\Data\003\tms\tds\db\migration\V2__demo_data.sql"


def luhn(payload: str) -> str:
    """Python 侧参考实现（与 SQL fn_luhn 同算法），仅用于生成时自检"""
    total = 0
    for i, ch in enumerate(reversed(payload)):
        d = int(ch)
        pos = i + 2
        if pos % 2 == 0:
            d *= 2
            if d > 9:
                d -= 9
        total += d
    return str((10 - total % 10) % 10)


def date_expr(off: int) -> str:
    if off >= 0:
        return f"DATE_ADD(@today, INTERVAL {off} DAY)"
    return f"DATE_SUB(@today, INTERVAL {-off} DAY)"


# (order_id, channel_id, 折扣, product_id, 面价, 份数, 游玩日偏移, 状态, 票码分布, 是否支付, 是否退款, 已核销数)
ORDERS = [
    (1, 1, 0.85, 1,  128.00, 3,   3, 1, True,  False, 0),   # 云栖谷成人票   已出票
    (2, 1, 0.85, 4,  288.00, 2, -10, 3, True,  False, 2),   # 云栖谷亲子联票 已完成
    (3, 2, 0.88, 6,  158.00, 5,   7, 0, False, False, 0),   # 青峦山成人票   待支付(不生成票码)
    (4, 2, 0.88, 11,  98.00, 4,   5, 6, True,  True,  0),   # 碧海成人票     已退款(票码作废)
    (5, 1, 0.85, 14, 198.00, 6,   1, 2, True,  False, 2),   # 碧海水上联票   部分核销
]

PRODUCT_NAME = {
    1: '云栖谷成人票', 4: '云栖谷亲子联票', 6: '青峦山成人票',
    11: '碧海湖滨成人票', 14: '碧海水上项目联票',
}
# 订单创建时间（相对 NOW）
CREATED = {1: "INTERVAL 2 DAY", 2: "INTERVAL 12 DAY", 3: "INTERVAL 12 MINUTE",
           4: "INTERVAL 4 DAY", 5: "INTERVAL 1 DAY"}

L = []
A = L.append

A("-- ---------------------------------------------------------------------")
A("-- 7. 演示订单 / 明细 / 票码 / 支付流水")
A("--    所有日期相对 CURDATE()/NOW() 生成，任何时候执行都是「最近」的演示数据；")
A("--    票码校验位由 fn_luhn() 实时计算，随游玩日期变化依然有效。")
A("-- ---------------------------------------------------------------------")
A("")
A("SET @today = CURDATE();")
A("")
A("-- 7.0 Luhn 校验位函数（幂等重建；M3 出票时 Java 侧实现同一算法）")
A("--     注意: 函数体含分号, 必须用 DELIMITER 包裹, 只能用 mysql 客户端(source/<)执行")
A("DROP FUNCTION IF EXISTS fn_luhn;")
A("DELIMITER $$")
A("CREATE FUNCTION fn_luhn(p_body CHAR(21)) RETURNS CHAR(1) DETERMINISTIC")
A("BEGIN")
A("  DECLARE i INT DEFAULT 1;")
A("  DECLARE n INT DEFAULT CHAR_LENGTH(p_body);")
A("  DECLARE total INT DEFAULT 0;")
A("  DECLARE d INT;")
A("  WHILE i <= n DO")
A("    SET d = CAST(SUBSTRING(p_body, i, 1) AS UNSIGNED);")
A("    IF (n - i + 2) % 2 = 0 THEN")
A("      SET d = d * 2;")
A("      IF d > 9 THEN SET d = d - 9; END IF;")
A("    END IF;")
A("    SET total = total + d;")
A("    SET i = i + 1;")
A("  END WHILE;")
A("  RETURN CAST((10 - (total % 10)) % 10 AS CHAR);")
A("END$$")
A("DELIMITER ;")
A("")

A("-- 7.1 订单主表")
A("INSERT INTO distribution_order")
A(" (id, order_no, channel_id, total_amount, refund_amount, status,")
A("  pay_time, cancel_time, finish_time, remark,")
A("  refund_reason, refund_apply_time, refund_audit_time, refund_auditor_id, refund_audit_remark, create_time)")
A("VALUES")
rows = []
for (oid, ch, disc, pid, face, qty, off, st, paid, refunded, _n) in ORDERS:
    amount = round(round(face * disc, 2) * qty, 2)
    created = f"DATE_SUB(NOW(), {CREATED[oid]})"
    order_no = f"CONCAT('TDS', DATE_FORMAT({date_expr(off)}, '%Y%m%d'), '{oid:06d}')"
    if st == 0:
        pay, cancel, finish = "NULL", "NULL", "NULL"
        remark = "'渠道商下单待支付(演示超时取消用例)'"
        rr = ra = rt = rid = rrem = "NULL"
    elif st == 1:
        pay, cancel, finish = created, "NULL", "NULL"
        remark = "'已支付并出票, 待游玩日核销'"
        rr = ra = rt = rid = rrem = "NULL"
    elif st == 3:
        pay = created
        cancel = "NULL"
        finish = "DATE_SUB(NOW(), INTERVAL 10 DAY)"
        remark = "'游玩日已过, 全部票码核销完成'"
        rr = ra = rt = rid = rrem = "NULL"
    elif st == 6:
        pay = created
        cancel = finish = "NULL"
        remark = "'游客行程变更, 已审核通过并账面退款'"
        rr = "'游客行程变更, 申请全额退款'"
        ra = rt = "DATE_SUB(NOW(), INTERVAL 3 DAY)"
        rid = "2"
        rrem = "'符合游玩日前一日18:00前退票规则, 同意退款'"
    else:
        pay, cancel, finish = created, "NULL", "NULL"
        remark = "'6张票中已核销2张, 剩余待核销'"
        rr = ra = rt = rid = rrem = "NULL"
    rows.append(
        f" ({oid}, {order_no}, {ch}, {amount:.2f}, {amount if refunded else 0:.2f}, {st},\n"
        f"  {pay}, {cancel}, {finish}, {remark},\n"
        f"  {rr}, {ra}, {rt}, {rid}, {rrem}, {created})"
    )
A(",\n".join(rows))
A("ON DUPLICATE KEY UPDATE total_amount = VALUES(total_amount), status = VALUES(status),")
A("  pay_time = VALUES(pay_time), refund_reason = VALUES(refund_reason), refund_auditor_id = VALUES(refund_auditor_id);")
A("")

A("-- 7.2 订单明细（unit_price 为下单时的渠道分销价快照）")
A("INSERT INTO order_item")
A(" (id, order_id, product_id, product_name, travel_date, quantity, unit_price, subtotal, refunded_qty)")
A("VALUES")
items = []
for (oid, ch, disc, pid, face, qty, off, st, paid, refunded, _n) in ORDERS:
    price = round(face * disc, 2)
    items.append(
        f" ({oid}, {oid}, {pid}, '{PRODUCT_NAME[pid]}', {date_expr(off)}, {qty}, "
        f"{price:.2f}, {price * qty:.2f}, {qty if refunded else 0})"
    )
A(",\n".join(items))
A("ON DUPLICATE KEY UPDATE product_name = VALUES(product_name), quantity = VALUES(quantity),")
A("  unit_price = VALUES(unit_price), subtotal = VALUES(subtotal), refunded_qty = VALUES(refunded_qty);")
A("")

A("-- 7.3 票码（22 位纯数字: 渠道2+产品4+游玩日8+明细3+票序4 = 21 位主体 + 1 位 Luhn 校验位）")
A("--     待支付订单(状态0)尚未出票，不生成票码")
A("--     注: 同样规避 CTE + ON DUPLICATE 的解析限制，票序用 1~20 常量派生表。")
A("INSERT INTO ticket_code")
A(" (ticket_code, order_id, order_item_id, channel_id, product_id, travel_date, status, verify_time, verify_user_id)")
A("SELECT")
A("  CONCAT(LPAD(o.channel_id, 2, '0'),")
A("         LPAD(oi.product_id, 4, '0'),")
A("         DATE_FORMAT(oi.travel_date, '%Y%m%d'),")
A("         LPAD(oi.id, 3, '0'),")
A("         LPAD(s.n, 4, '0'),")
A("         fn_luhn(CONCAT(LPAD(o.channel_id, 2, '0'), LPAD(oi.product_id, 4, '0'),")
A("                        DATE_FORMAT(oi.travel_date, '%Y%m%d'), LPAD(oi.id, 3, '0'), LPAD(s.n, 4, '0')))),")
A("  o.id, oi.id, o.channel_id, oi.product_id, oi.travel_date,")
A("  CASE o.id")
A("    WHEN 2 THEN 1")
A("    WHEN 4 THEN 2")
A("    WHEN 5 THEN IF(s.n <= 2, 1, 0)")
A("    ELSE 0")
A("  END,")
A("  CASE")
A("    WHEN o.id = 2 THEN DATE_SUB(NOW(), INTERVAL 10 DAY)")
A("    WHEN o.id = 5 AND s.n <= 2 THEN DATE_SUB(NOW(), INTERVAL 6 HOUR)")
A("    ELSE NULL")
A("  END,")
A("  CASE WHEN (o.id = 2 OR (o.id = 5 AND s.n <= 2)) THEN 2 ELSE NULL END")
A("FROM distribution_order o")
A("JOIN order_item oi ON oi.order_id = o.id")
A("CROSS JOIN (SELECT 1 n UNION ALL SELECT 2  UNION ALL SELECT 3  UNION ALL SELECT 4  UNION ALL SELECT 5")
A("            UNION ALL SELECT 6  UNION ALL SELECT 7  UNION ALL SELECT 8  UNION ALL SELECT 9  UNION ALL SELECT 10")
A("            UNION ALL SELECT 11 UNION ALL SELECT 12 UNION ALL SELECT 13 UNION ALL SELECT 14 UNION ALL SELECT 15")
A("            UNION ALL SELECT 16 UNION ALL SELECT 17 UNION ALL SELECT 18 UNION ALL SELECT 19 UNION ALL SELECT 20) s")
A("WHERE o.status <> 0 AND s.n <= oi.quantity")
A("ON DUPLICATE KEY UPDATE status = VALUES(status), verify_time = VALUES(verify_time),")
A("  verify_user_id = VALUES(verify_user_id);")
A("")

A("-- 7.4 支付流水（1订单支付 / 2订单退款；订单3待支付无流水）")
A("INSERT INTO payment_record (biz_type, biz_no, channel_id, amount, pay_way, pay_no, pay_time, remark)")
A("SELECT v.biz_type, o.order_no, o.channel_id, v.amount, 1,")
A("       CONCAT('PAY', DATE_FORMAT(v.pay_time, '%Y%m%d'), LPAD(o.id, 4, '0'), v.sn), v.pay_time, v.remark")
A("FROM (")
pay_rows = []
for (oid, ch, disc, pid, face, qty, off, st, paid, refunded, _n) in ORDERS:
    if not paid:
        continue
    amount = round(round(face * disc, 2) * qty, 2)
    lead = "  UNION ALL " if pay_rows else "  "
    pay_rows.append(
        f"{lead}SELECT 1 AS biz_type, {oid} AS order_id, {amount:.2f} AS amount, "
        f"DATE_SUB(NOW(), {CREATED[oid]}) AS pay_time, '模拟支付成功' AS remark, '1' AS sn"
    )
    if refunded:
        pay_rows.append(
            f"  UNION ALL SELECT 2, {oid}, {amount:.2f}, DATE_SUB(NOW(), INTERVAL 3 DAY), "
            f"'退款审核通过, 账面退款冲减应结', '2'"
        )
A("\n".join(pay_rows))
A(") v JOIN distribution_order o ON o.id = v.order_id")
A("ON DUPLICATE KEY UPDATE amount = VALUES(amount), remark = VALUES(remark);")
A("")

A("-- 7.5 回填库存占用（对应演示订单的锁定量/已售量）")
A("UPDATE ticket_stock SET sold_qty   = 3 WHERE product_id = 1  AND travel_date = DATE_ADD(@today, INTERVAL 3 DAY);")
A("UPDATE ticket_stock SET sold_qty   = 2 WHERE product_id = 4  AND travel_date = DATE_SUB(@today, INTERVAL 10 DAY);")
A("UPDATE ticket_stock SET locked_qty = 5 WHERE product_id = 6  AND travel_date = DATE_ADD(@today, INTERVAL 7 DAY);")
A("UPDATE ticket_stock SET sold_qty   = 6 WHERE product_id = 14 AND travel_date = DATE_ADD(@today, INTERVAL 1 DAY);")
A("-- 订单4已退款, 库存已释放, 产品11 对应日期 sold_qty 保持 0")
A("")
A("-- =====================================================================")
A("-- 执行后自检（期望: scenic=3, product=15, channel=10, price=150, stock=1350,")
A("--               document=4, chunk=12, order=5, item=5, code=15, pay=5, snapshot=0）")
A("-- 注: pay=5 指 4 笔订单支付(订单1/2/4/5) + 1 笔订单4退款; 订单3待支付无流水。")
A("--     snapshot 由 M2 的 StockSnapshotJob 生成, M0 阶段为 0。")
A("-- =====================================================================")
A("-- SELECT (SELECT COUNT(*) FROM scenic_spot) a, (SELECT COUNT(*) FROM ticket_product) b,")
A("--        (SELECT COUNT(*) FROM channel) c, (SELECT COUNT(*) FROM product_channel_price) d,")
A("--        (SELECT COUNT(*) FROM ticket_stock) e, (SELECT COUNT(*) FROM policy_document) f,")
A("--        (SELECT COUNT(*) FROM policy_chunk) g, (SELECT COUNT(*) FROM distribution_order) h,")
A("--        (SELECT COUNT(*) FROM order_item) i, (SELECT COUNT(*) FROM ticket_code) j,")
A("--        (SELECT COUNT(*) FROM payment_record) k;")

sql = "\n".join(L)

# 幂等替换：若已存在第 7 节则先截掉，再重新追加
src = io.open(OUT, encoding="utf-8").read()
MARK = "-- 7. 演示订单 / 明细 / 票码 / 支付流水"
if MARK in src:
    i = src.index(MARK)
    j = src.rindex("-- ---------------------------------------------------------------------", 0, i)
    src = src[:j].rstrip()
io.open(OUT, "w", encoding="utf-8", newline="\n").write(src + "\n\n" + sql + "\n")

print("追加 SQL 行数:", sql.count("\n") + 1)
print("Luhn 自检 7992739871 ->", luhn("7992739871"), "(应为 3)")
print("样例主体 010001202609040010001 ->", luhn("010001202609040010001"))
