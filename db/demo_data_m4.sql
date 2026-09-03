-- ============================================================
-- M4 演示数据生成脚本
-- 规格书 10.1 数据量假设: 3 景区 / 15 产品 / 10 渠道 / 5 万订单 / 12 万票码
-- 覆盖范围: 近 @days 天(默认180), 7 个在营渠道(channel.id 1~7) x 15 个上架产品(ticket_product.id 1~15)
-- 设计要点:
--   1. 订单量随时间递增(越近越多) + 周末加成, 使趋势折线有真实形态
--   2. 状态分布贴近真实: 88%已完成 / 5%部分核销 / 3%已出票 / 各1.5%退款中·已退款 / 1%已取消 / 0.5%待支付
--   3. 票码状态与订单状态严格自洽(已完成->全核销, 部分核销->六成核销, 已退款->全作废, 未支付->无票码)
--   4. 订单号前缀 DMO 便于重复执行时清理
-- 幂等: 每次执行先清理 DMO 前缀数据, 可反复运行
-- 注意: 随机数一律先在临时表里物化, 避免 CTE 合并导致 RAND() 重复求值产生自相矛盾的数据
-- ============================================================

SET @days = 180;          -- 历史天数
SET @base = 150;          -- 每日基础单量
SET @growth = 250;        -- 增长幅度(越近越多)

-- ---------- 0. 清理旧演示数据 ----------
DELETE FROM ticket_code WHERE order_id IN (
  SELECT id FROM (SELECT id FROM distribution_order WHERE order_no LIKE 'DMO%') x);
DELETE FROM order_item WHERE order_id IN (
  SELECT id FROM (SELECT id FROM distribution_order WHERE order_no LIKE 'DMO%') x);
DELETE FROM payment_record WHERE biz_no LIKE 'DMO%';
DELETE FROM distribution_order WHERE order_no LIKE 'DMO%';

-- ---------- 1. 每日订单数(递增 + 周末加成 + 随机抖动) ----------
DROP TEMPORARY TABLE IF EXISTS tmp_day;
CREATE TEMPORARY TABLE tmp_day (d DATE PRIMARY KEY, cnt INT);
INSERT INTO tmp_day (d, cnt)
WITH RECURSIVE s(n) AS (SELECT 0 UNION ALL SELECT n + 1 FROM s WHERE n < @days)
SELECT
  DATE_SUB(CURDATE(), INTERVAL n DAY),
  -- 今天只过了部分时间, 按已过小时数折算, 避免"今日销售额"恒为 0
  FLOOR((@base
        + @growth * POW((@days - n) / (@days * 1.0), 1.3)
        + (DAYOFWEEK(DATE_SUB(CURDATE(), INTERVAL n DAY)) IN (1, 7)) * 60
        + RAND() * 40)
        * CASE WHEN n = 0 THEN GREATEST(0.08, HOUR(NOW()) / 24.0) ELSE 1 END)
FROM s;

-- ---------- 2. 展开为订单行(物化, 保证每行独立取随机值) ----------
-- 注意: 随机数必须先落列, 再单独 UPDATE 计算 st。
-- 若在同一条 SELECT 里写 `CASE WHEN r1 < ... END`, MySQL 会把派生表合并后
-- 将 r1 替换回 RAND() 表达式, 导致每个 WHEN 分支各取一个全新随机数,
-- 状态分布被扭曲(实测已完成单从 87.5% 掉到 74.7%)。
DROP TEMPORARY TABLE IF EXISTS tmp_base;
CREATE TEMPORARY TABLE tmp_base (
  rid      INT AUTO_INCREMENT PRIMARY KEY,
  order_no VARCHAR(32) NOT NULL,
  d        DATE, k INT,
  ch INT, pd INT, qty INT, up DECIMAL(10, 2),
  st INT,
  r1 DOUBLE, r2 DOUBLE, r3 DOUBLE, r4 DOUBLE, r5 DOUBLE,
  INDEX idx_ono (order_no)
);
INSERT INTO tmp_base (order_no, d, k, ch, pd, qty, up, r1, r2, r3, r4, r5)
WITH RECURSIVE k(k) AS (SELECT 1 UNION ALL SELECT k + 1 FROM k WHERE k < 800)
SELECT
  CONCAT('DMO', DATE_FORMAT(d.d, '%Y%m%d'), LPAD(k.k, 5, '0')),
  d.d, k.k,
  1 + FLOOR(RAND() * 7),      -- 渠道 1~7(在营)
  1 + FLOOR(RAND() * 15),     -- 产品 1~15(上架)
  1 + FLOOR(RAND() * 4),      -- 张数 1~4
  30 + FLOOR(RAND() * 170),   -- 单价 30~199
  RAND(), RAND(), RAND(), RAND(), RAND()
FROM tmp_day d
JOIN k ON k.k <= d.cnt;

-- 由已物化的 r1 推导订单状态(分布: 87.5%已完成 / 5%部分核销 / 3%已出票 / 各1.5%退款中·已退款 / 1%已取消 / 0.5%待支付)
UPDATE tmp_base SET st =
  CASE WHEN r1 < 0.005 THEN 0    -- 待支付
       WHEN r1 < 0.015 THEN 4    -- 已取消
       WHEN r1 < 0.030 THEN 6    -- 已退款
       WHEN r1 < 0.045 THEN 5    -- 退款中
       WHEN r1 < 0.075 THEN 1    -- 已出票
       WHEN r1 < 0.125 THEN 2    -- 部分核销
       ELSE 3 END;               -- 已完成

-- ---------- 3. 插入订单主表 ----------
INSERT INTO distribution_order
  (order_no, channel_id, total_amount, refund_amount, status,
   pay_time, cancel_time, finish_time, create_time, update_time, deleted)
SELECT
  b.order_no,
  b.ch,
  ROUND(b.qty * b.up, 2),
  CASE WHEN b.st = 6 THEN ROUND(b.qty * b.up, 2) ELSE 0 END,
  b.st,
  -- 当日订单的支付时间截断到当前时刻, 避免出现"未来时间"的流水
  CASE WHEN b.st IN (0, 4) THEN NULL
       ELSE LEAST(TIMESTAMPADD(SECOND, FLOOR(b.r2 * 46800), TIMESTAMP(b.d, '08:00:00')), NOW()) END,
  CASE WHEN b.st = 4 THEN TIMESTAMPADD(SECOND, FLOOR(b.r3 * 46800), TIMESTAMP(b.d, '08:00:00'))
       ELSE NULL END,
  CASE WHEN b.st = 3 THEN TIMESTAMPADD(SECOND, FLOOR(b.r4 * 46800), TIMESTAMP(b.d, '08:00:00'))
       ELSE NULL END,
  TIMESTAMPADD(SECOND, FLOOR(b.r5 * 46800), TIMESTAMP(b.d, '08:00:00')),
  NOW(),
  0
FROM tmp_base b;

-- ---------- 4. 订单明细(每单一 item) ----------
INSERT INTO order_item
  (order_id, product_id, product_name, travel_date, quantity, unit_price, subtotal, refunded_qty, create_time)
SELECT
  o.id,
  b.pd,
  p.product_name,
  DATE_ADD(DATE(o.pay_time),
           INTERVAL LEAST(FLOOR(b.r2 * 15), GREATEST(0, DATEDIFF(CURDATE(), DATE(o.pay_time)))) DAY),
  b.qty,
  b.up,
  ROUND(b.qty * b.up, 2),
  CASE WHEN o.status = 6 THEN b.qty ELSE 0 END,
  o.pay_time
FROM tmp_base b
JOIN distribution_order o ON o.order_no = b.order_no
JOIN ticket_product p ON p.id = b.pd
-- st=0 待支付 / st=4 已取消: 不产生明细与票码(与 OrderService 语义一致)
WHERE b.st IN (1, 2, 3, 5, 6);

-- ---------- 5. 票码(先物化展开行与随机数, 保证 status/verify_time 自洽) ----------
DROP TEMPORARY TABLE IF EXISTS tmp_ticket;
CREATE TEMPORARY TABLE tmp_ticket (
  item_id     BIGINT,
  order_id    BIGINT,
  channel_id  BIGINT,
  product_id  BIGINT,
  travel_date DATE,
  seq         INT,
  st          INT,
  rv          DOUBLE,
  rv2         DOUBLE,
  pay_time    DATETIME
);
INSERT INTO tmp_ticket
WITH RECURSIVE q(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM q WHERE n < 4)
SELECT oi.id, oi.order_id, o.channel_id, oi.product_id, oi.travel_date,
       q.n, o.status, RAND(), RAND(), o.pay_time
FROM order_item oi
JOIN distribution_order o ON o.id = oi.order_id
JOIN q ON q.n <= oi.quantity
WHERE o.order_no LIKE 'DMO%' AND o.status IN (1, 2, 3, 5, 6);

INSERT INTO ticket_code
  (ticket_code, order_id, order_item_id, channel_id, product_id, travel_date,
   status, verify_time, verify_user_id, create_time, update_time)
SELECT
  -- 22 位: 前 12 位由 item_id(10) + 序号(2) 定宽构成 -> 全局唯一
  CONCAT(LPAD(t.item_id, 10, '0'), LPAD(t.seq, 2, '0'), LPAD(FLOOR(t.rv2 * 1000000000), 10, '0')),
  t.order_id,
  t.item_id,
  t.channel_id,
  t.product_id,
  t.travel_date,
  CASE WHEN t.st = 3 THEN 1                        -- 已完成 -> 全核销
       WHEN t.st = 6 THEN 2                        -- 已退款 -> 全作废
       WHEN t.st = 2 AND t.rv < 0.6 THEN 1         -- 部分核销 -> 六成核销
       ELSE 0 END,                                 -- 已出票/退款中 -> 未使用
  CASE WHEN t.st = 3 THEN TIMESTAMPADD(SECOND, FLOOR(t.rv2 * 28800), TIMESTAMP(t.travel_date, '09:00:00'))
       WHEN t.st = 2 AND t.rv < 0.6 THEN TIMESTAMPADD(SECOND, FLOOR(t.rv2 * 28800), TIMESTAMP(t.travel_date, '09:00:00'))
       ELSE NULL END,
  CASE WHEN t.st = 3 THEN 2
       WHEN t.st = 2 AND t.rv < 0.6 THEN 2
       ELSE NULL END,
  t.pay_time,
  NOW()
FROM tmp_ticket t;

-- ---------- 6. 结果核对 ----------
SELECT '订单' AS 表, COUNT(*) AS 行数 FROM distribution_order WHERE order_no LIKE 'DMO%'
UNION ALL SELECT '订单明细', COUNT(*) FROM order_item oi JOIN distribution_order o ON o.id = oi.order_id WHERE o.order_no LIKE 'DMO%'
UNION ALL SELECT '票码', COUNT(*) FROM ticket_code tc JOIN distribution_order o ON o.id = tc.order_id WHERE o.order_no LIKE 'DMO%'
UNION ALL SELECT '已核销票码', COUNT(*) FROM ticket_code tc JOIN distribution_order o ON o.id = tc.order_id WHERE o.order_no LIKE 'DMO%' AND tc.status = 1;
