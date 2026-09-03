"""NL2SQL 白名单定义(规格书 8.2 / 8.7).

设计要点:
  - 列取自 MySQL information_schema 实际结构(2026-09-02 核对), 保证 LLM 生成的 SQL 可执行;
  - **脱敏**: channel.contact_phone / license_no 等联系方式与证件号不进白名单(规格书 8.7-8),
    LLM 看不到这些列, 因此也无法生成查询它们的 SQL;
  - 逻辑删除: 仅 distribution_order、ticket_product、scenic_spot、channel 这 4 张表有 deleted 字段, schema 提示里要求 LLM 仅为这些表显式带 `deleted=0`; order_item、ticket_code、ticket_stock、settlement_bill 无 deleted 字段, 禁止加;
  - 本模块是安全校验器(sql_guard)的唯一事实来源, 改表结构必须同步改这里。
"""

# ---------------------------------------------------------------- 表白名单

WHITELIST_TABLES: frozenset[str] = frozenset({
    "distribution_order",
    "order_item",
    "ticket_product",
    "scenic_spot",
    "channel",
    "ticket_code",
    "ticket_stock",
    "settlement_bill",
})

# ---------------------------------------------------------------- 列白名单
# 与给 LLM 的 schema 提示严格一致: 提示里没出现的列, 生成出来也会被校验器拒绝。

TABLE_COLUMNS: dict[str, frozenset[str]] = {
    "distribution_order": frozenset({
        "id", "order_no", "channel_id", "total_amount", "refund_amount",
        "status", "pay_time", "cancel_time", "finish_time", "create_time", "deleted",
    }),
    "order_item": frozenset({
        "id", "order_id", "product_id", "product_name", "travel_date",
        "quantity", "unit_price", "subtotal", "refunded_qty", "create_time",
    }),
    "ticket_product": frozenset({
        "id", "spot_id", "product_name", "product_type", "face_price",
        "valid_days", "status", "deleted", "create_time",
    }),
    "scenic_spot": frozenset({
        "id", "spot_name", "province", "city", "status", "deleted", "create_time",
    }),
    "channel": frozenset({
        "id", "channel_name", "settle_type", "status", "deleted", "create_time",
    }),
    "ticket_code": frozenset({
        "id", "ticket_code", "order_id", "order_item_id", "channel_id", "product_id",
        "travel_date", "status", "verify_time", "create_time",
    }),
    "ticket_stock": frozenset({
        "id", "product_id", "travel_date", "total_qty", "locked_qty", "sold_qty",
        "version", "create_time",
    }),
    "settlement_bill": frozenset({
        "id", "bill_no", "channel_id", "period_start", "period_end", "sales_amount",
        "refund_amount", "adjust_amount", "payable_amount", "paid_amount",
        "status", "confirm_time", "create_time",
    }),
}

# 所有白名单列的并集(不带表前缀的场景校验用)
ALL_COLUMNS: frozenset[str] = frozenset().union(*TABLE_COLUMNS.values())

# ---------------------------------------------------------------- 给 LLM 的 schema 提示

TABLE_DDL_HINT = """
distribution_order(id, order_no, channel_id, total_amount DECIMAL 订单总额, refund_amount DECIMAL 退款金额,
  status TINYINT 0待支付 1已出票 2部分核销 3已完成 4已取消 5退款中 6已退款,
  pay_time DATETIME 支付时间, create_time DATETIME, deleted TINYINT 逻辑删除 0有效)
order_item(id, order_id, product_id, product_name VARCHAR 产品名快照, travel_date DATE 游玩日期,
  quantity INT 张数, unit_price DECIMAL 渠道单价, subtotal DECIMAL 小计=quantity*unit_price, refunded_qty INT)
ticket_product(id, spot_id, product_name, product_type TINYINT 1成人 2儿童 3优惠 4联票,
  face_price DECIMAL 票面价, valid_days INT 有效期内可用天数, status TINYINT 1在售 0下架, deleted)
scenic_spot(id, spot_name, province, city, status, deleted)
channel(id, channel_name, settle_type TINYINT 结算方式, status TINYINT 0待审核 1已通过 2已冻结, deleted)
ticket_code(id, ticket_code VARCHAR 票码, order_id, product_id, travel_date DATE,
  status TINYINT 0未使用 1已核销 2已作废, verify_time DATETIME 核销时间)
ticket_stock(id, product_id, travel_date DATE, total_qty INT 总库存, locked_qty INT 锁定, sold_qty INT 已售)
settlement_bill(id, bill_no, channel_id, period_start DATE, period_end DATE, sales_amount DECIMAL 销售额,
  refund_amount DECIMAL, adjust_amount DECIMAL 调整额, payable_amount DECIMAL 应结, paid_amount DECIMAL 已回款,
  status TINYINT 0待确认 1渠道已确认 2部分回款 3已结清)
"""

# ---------------------------------------------------------------- few-shot 示例

FEW_SHOTS: list[tuple[str, str]] = [
    (
        "上个月销售额最高的3个产品",
        "SELECT oi.product_name, SUM(oi.subtotal) AS sales FROM order_item oi "
        "JOIN distribution_order o ON o.id = oi.order_id "
        "WHERE o.deleted = 0 AND o.status IN (1,2,3) "
        "AND o.pay_time >= '2026-08-01' AND o.pay_time < '2026-09-01' "
        "GROUP BY oi.product_name ORDER BY sales DESC LIMIT 3",
    ),
    (
        "各渠道的订单量分别是多少",
        "SELECT c.channel_name, COUNT(o.id) AS order_count FROM distribution_order o "
        "JOIN channel c ON c.id = o.channel_id "
        "WHERE o.deleted = 0 AND o.status IN (1,2,3) "
        "GROUP BY c.channel_name ORDER BY order_count DESC LIMIT 200",
    ),
    (
        "今天已核销的票有多少张",
        "SELECT COUNT(*) AS verified_count FROM ticket_code "
        "WHERE status = 1 AND verify_time >= '2026-09-02' AND verify_time < '2026-09-03' LIMIT 200",
    ),
    (
        "最近7天每天的销售额",
        "SELECT DATE(o.pay_time) AS day, SUM(o.total_amount) AS sales FROM distribution_order o "
        "WHERE o.deleted = 0 AND o.status IN (1,2,3) AND o.pay_time >= '2026-08-26' "
        "GROUP BY DATE(o.pay_time) ORDER BY day LIMIT 200",
    ),
]
