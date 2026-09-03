-- =====================================================================
-- TDS 种子数据 V2 —— 演示数据（答辩演示 / 压测 / 报表图表用）
-- 依赖: V1__init.sql + V1__init_data.sql 已执行
-- 幂等: 可重复执行。M6「一键重置到答辩演示状态」= 重跑本文件
-- 内容: 3 景区 / 15 产品 / 8 个补充渠道(合计10) / 渠道价150条 /
--       90天日历库存 / 4 篇政策文档+12 切片 / 5 笔演示订单+明细+票码+支付流水
-- 说明: 景区名、渠道名均为虚构，与规格书【待确认】虚构命名方案一致
-- =====================================================================

USE ticket_distribution;

-- ---------------------------------------------------------------------
-- 1. 渠道商（id=1、2 见 V1__init_data.sql，此处补 3~10，合计 10 个）
--    status: 1正常(演示主用)  0待审核(演示入驻审核流)  3冻结(演示状态控制)
-- ---------------------------------------------------------------------
INSERT INTO channel (id, channel_name, contact_name, contact_phone, license_no, settle_type, status, reject_reason) VALUES
 (3,  '悦行假期国际旅行社', '王敏',   '13800138003', '91310000MA1FL0056A', 2, 1, NULL),
 (4,  '星野文旅分销',       '李昊',   '13800138004', '91310000MA1FL0078B', 1, 1, NULL),
 (5,  '途之乐票务',         '赵雪',   '13800138005', '91310000MA1FL0090C', 2, 1, NULL),
 (6,  '云帆商旅服务',       '孙鹏',   '13800138006', '91310000MA1FL0112D', 1, 1, NULL),
 (7,  '汇通票务代理',       '周婷',   '13800138007', '91310000MA1FL0134E', 2, 1, NULL),
 (8,  '悠然假期',           '吴磊',   '13800138008', '91310000MA1FL0156F', 1, 0, NULL),
 (9,  '大众假期连锁',       '鄭雅文', '13800138009', '91310000MA1FL0178G', 2, 0, NULL),
 (10, '天域会展服务',       '何斌',   '13800138010', NULL,                 1, 3, '营业执照过期未更新')
ON DUPLICATE KEY UPDATE contact_name = VALUES(contact_name), status = VALUES(status), reject_reason = VALUES(reject_reason);

-- ---------------------------------------------------------------------
-- 2. 景区（虚构名称）
-- ---------------------------------------------------------------------
INSERT INTO scenic_spot (id, spot_name, province, city, address, description, status) VALUES
 (1, '云栖谷生态旅游区',   '浙江省', '杭州市', '杭州市西湖区云栖路 168 号',   '虚构演示景区：以竹海、溪谷与云海日出为主的自然生态景区，含观光车与夜游项目。', 1),
 (2, '青峦山国家森林公园', '湖南省', '湘西州', '湘西州永顺县青峦山镇 1 号',   '虚构演示景区：原始次生林与索道观光为主，含玻璃栈道、峡谷漂流等收费项目。', 1),
 (3, '碧海湖滨度假区',     '海南省', '三亚市', '三亚市海棠湾碧海路 88 号',    '虚构演示景区：滨海度假区，含水上乐园、日落观景台与沙滩夜市。', 1)
ON DUPLICATE KEY UPDATE city = VALUES(city), description = VALUES(description), status = VALUES(status);

-- ---------------------------------------------------------------------
-- 3. 门票产品（15 个：每景区 5 个）
--    product_type: 1成人票 2儿童票 3优惠票 4联票
-- ---------------------------------------------------------------------
INSERT INTO ticket_product
 (id, spot_id, product_name, product_type, face_price, valid_days, refund_policy_text, description, status) VALUES
 -- 云栖谷生态旅游区
 (1,  1, '云栖谷成人票',     1, 128.00, 1, '游玩日前 1 天 18:00 前可退，收取 10% 手续费；游玩日当天不可退。', '含景区大门票，不含观光车与夜游。', 1),
 (2,  1, '云栖谷儿童票',     2,  64.00, 1, '游玩日前 1 天 18:00 前可退，收取 10% 手续费；游玩日当天不可退。', '适用 1.2m(含)-1.5m(不含) 儿童。', 1),
 (3,  1, '云栖谷优待票',     3,  88.00, 1, '游玩日前 1 天 18:00 前可退，收取 10% 手续费；游玩日当天不可退。', '适用 60 周岁以上老人、学生、现役军人，凭证件入园。', 1),
 (4,  1, '云栖谷亲子联票',   4, 288.00, 1, '联票未核销可整单退，已在任一点核销后不可退。', '含 2 成人 + 1 儿童大门票及观光车往返。', 1),
 (5,  1, '云栖谷夜游专场票', 1,  78.00, 1, '游玩日前 1 天 18:00 前可退，逾期不可退。', '18:30 后入园，含灯光秀观赏区。', 1),
 -- 青峦山国家森林公园
 (6,  2, '青峦山成人票',     1, 158.00, 2, '游玩日前 2 天 18:00 前可退，收取 5% 手续费；游玩日当天不可退。', '含景区大门票，两天内可二次入园。', 1),
 (7,  2, '青峦山儿童票',     2,  79.00, 2, '游玩日前 2 天 18:00 前可退，收取 5% 手续费；游玩日当天不可退。', '适用 1.2m(含)-1.5m(不含) 儿童。', 1),
 (8,  2, '青峦山优待票',     3, 108.00, 2, '游玩日前 2 天 18:00 前可退，收取 5% 手续费；游玩日当天不可退。', '适用学生、老人、残疾人，凭证件入园。', 1),
 (9,  2, '青峦山索道联票',   4, 238.00, 1, '联票未核销可整单退，索道已使用则不退。', '含大门票 + 往返索道 + 玻璃栈道。', 1),
 (10, 2, '青峦山年卡',       4, 398.00, 365, '年卡一经售出不支持退款，可在有效期内不限次入园。', '实名制年卡，365 天内不限次数（不含索道）。', 1),
 -- 碧海湖滨度假区
 (11, 3, '碧海湖滨成人票',   1,  98.00, 1, '游玩日前 1 天 18:00 前可退，收取 10% 手续费；游玩日当天不可退。', '含沙滩区与日落观景台，不含水上项目。', 1),
 (12, 3, '碧海湖滨儿童票',   2,  49.00, 1, '游玩日前 1 天 18:00 前可退，收取 10% 手续费；游玩日当天不可退。', '适用 1.0m(含)-1.4m(不含) 儿童，须成人陪同。', 1),
 (13, 3, '碧海湖滨优待票',   3,  68.00, 1, '游玩日前 1 天 18:00 前可退，收取 10% 手续费；游玩日当天不可退。', '适用老人、学生、教师，凭证件入园。', 1),
 (14, 3, '碧海水上项目联票', 4, 198.00, 1, '联票未核销可整单退，任一项目已核销则不退。', '含大门票 + 摩托艇 + 香蕉船 + 浮潜各一次。', 1),
 (15, 3, '碧海日落场票',     1,  88.00, 1, '游玩日前 1 天 18:00 前可退，逾期不可退。', '16:00 后入园，含日落观景台专属座位。', 1)
ON DUPLICATE KEY UPDATE face_price = VALUES(face_price), refund_policy_text = VALUES(refund_policy_text), status = VALUES(status);

-- ---------------------------------------------------------------------
-- 4. 渠道分销价（15 产品 × 10 渠道 = 150 条，按渠道等级给折扣）
--    折扣规则: id%3=1 → 0.85(核心渠道)  id%3=2 → 0.88  id%3=0 → 0.82(预付渠道量大价低)
--    冻结渠道(id=10)也保留历史报价, 但渠道商冻结时业务层禁止下单
--    生成方式用 INSERT...SELECT，避免手写 150 行，且加产品后重跑自动补齐
-- ---------------------------------------------------------------------
INSERT INTO product_channel_price (product_id, channel_id, price, start_date, end_date, status)
SELECT p.id,
       c.id,
       ROUND(p.face_price * CASE c.id % 3 WHEN 1 THEN 0.85 WHEN 2 THEN 0.88 ELSE 0.82 END, 2),
       CURDATE(),
       DATE_ADD(CURDATE(), INTERVAL 365 DAY),
       1
--    注意: 这里用逗号连接(而非 CROSS JOIN), 否则 ON DUPLICATE 会被 MySQL 当成 JOIN 的 ON 条件解析报错
FROM ticket_product p, channel c
ON DUPLICATE KEY UPDATE price = VALUES(price), end_date = VALUES(end_date), status = VALUES(status);

-- ---------------------------------------------------------------------
-- 5. 日历库存（15 产品 × 未来 90 天，合计 1350 条）
--    计划量按产品类型区分，周末上浮（用 DAYOFWEEK 模拟真实波动）
--    注: MySQL 8.0.33 不支持「派生表/最外层 CTE + ON DUPLICATE KEY UPDATE」，
--        故用 10×10 笛卡尔积生成 0~89 的日期偏移，而不是 WITH RECURSIVE。
-- ---------------------------------------------------------------------
INSERT INTO ticket_stock (product_id, travel_date, total_qty, locked_qty, sold_qty)
SELECT p.id,
       DATE_ADD(CURDATE(), INTERVAL (a.i * 10 + b.i) DAY),
       CASE p.product_type
         WHEN 1 THEN IF(DAYOFWEEK(DATE_ADD(CURDATE(), INTERVAL (a.i * 10 + b.i) DAY)) IN (1,7), 300, 200)
         WHEN 2 THEN IF(DAYOFWEEK(DATE_ADD(CURDATE(), INTERVAL (a.i * 10 + b.i) DAY)) IN (1,7), 150, 100)
         WHEN 3 THEN IF(DAYOFWEEK(DATE_ADD(CURDATE(), INTERVAL (a.i * 10 + b.i) DAY)) IN (1,7), 180, 120)
         ELSE        IF(DAYOFWEEK(DATE_ADD(CURDATE(), INTERVAL (a.i * 10 + b.i) DAY)) IN (1,7), 120,  80)
       END,
       0,
       0
FROM ticket_product p
CROSS JOIN (SELECT 0 i UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
            UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) a
CROSS JOIN (SELECT 0 i UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
            UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) b
WHERE a.i * 10 + b.i < 90
-- 重跑本文件时一并重置占用量，保证幂等（占用量随后由第 7 节演示订单回填）
ON DUPLICATE KEY UPDATE total_qty = VALUES(total_qty), locked_qty = 0, sold_qty = 0;

-- ---------------------------------------------------------------------
-- 6. 政策文档 + 切片（RAG 知识库语料，M5 智能客服直接可检索）
--    vector_id 留空，由 M5 向量化任务回填
-- ---------------------------------------------------------------------
INSERT INTO policy_document (id, doc_title, doc_type, related_product_id, file_name, file_path, file_size, chunk_count, status)
SELECT 1, '景区门票分销退改规则总则',   2, NULL, '退改规则总则.txt', 'uploads/policy/refund-policy.txt', 2048, 3, 1
WHERE NOT EXISTS (SELECT 1 FROM policy_document WHERE doc_title = '景区门票分销退改规则总则');
INSERT INTO policy_document (id, doc_title, doc_type, related_product_id, file_name, file_path, file_size, chunk_count, status)
SELECT 2, '渠道商入驻与结算管理办法',   1, NULL, '渠道结算办法.txt', 'uploads/policy/channel-settle.txt', 3072, 3, 1
WHERE NOT EXISTS (SELECT 1 FROM policy_document WHERE doc_title = '渠道商入驻与结算管理办法');
INSERT INTO policy_document (id, doc_title, doc_type, related_product_id, file_name, file_path, file_size, chunk_count, status)
SELECT 3, '云栖谷生态旅游区票务政策',   1, 1,    '云栖谷票务政策.txt', 'uploads/policy/yunqigu.txt',     1536, 3, 1
WHERE NOT EXISTS (SELECT 1 FROM policy_document WHERE doc_title = '云栖谷生态旅游区票务政策');
INSERT INTO policy_document (id, doc_title, doc_type, related_product_id, file_name, file_path, file_size, chunk_count, status)
SELECT 4, '分销平台常见问题 FAQ',       3, NULL, '常见问题FAQ.txt',  'uploads/policy/faq.txt',          2560, 3, 1
WHERE NOT EXISTS (SELECT 1 FROM policy_document WHERE doc_title = '分销平台常见问题 FAQ');

-- 文档 1 切片
INSERT INTO policy_chunk (id, document_id, chunk_index, content) VALUES
 (1, 1, 0, '第一条 退票时限。渠道商为游客提交的退票申请，须在游玩日期前一日 18:00 之前提出；超过该时点的申请，景区运营方有权不予受理。年卡、特价促销票一经售出不支持退款。'),
 (2, 1, 1, '第二条 手续费标准。游玩日前两日以上申请退票，免收手续费；游玩日前一日 18:00 前申请退票，按票面价收取 10% 手续费；青峦山景区产品适用优惠费率，仅收取 5% 手续费。退款金额按渠道分销价的实付金额计算，而非票面价。'),
 (3, 1, 2, '第三条 退款审核与时限。渠道商提交退款申请后，由平台运营人员在 1 个工作日内完成审核。审核通过后执行账面退款，即冲减该渠道商在结算单中的应结款项，不做原路退回。审核驳回时须填写驳回意见。')
ON DUPLICATE KEY UPDATE content = VALUES(content);

-- 文档 2 切片
INSERT INTO policy_chunk (id, document_id, chunk_index, content) VALUES
 (4, 2, 0, '第一章 入驻资质。申请入驻的渠道商须提交营业执照、联系人身份证明与联系电话。平台在 2 个工作日内完成资质审核，审核通过后渠道商方可登录并下单。审核驳回须注明理由，渠道商可补充材料后再次提交。'),
 (5, 2, 1, '第二章 结算方式。结算分为预付与月结两种。预付渠道须在账户余额充足时方可下单，下单时实时扣减；月结渠道按自然月出账，平台于每月 1 日生成上一账期的结算单（T+1），渠道商应在 5 个工作日内完成对账确认。'),
 (6, 2, 2, '第三章 对账与回款。结算单生成后，系统自动比对订单流水与支付流水，出现金额不一致时标记对账差异并写入差异原因。渠道商确认结算单后按约定账期回款，平台登记回款流水。结算单状态依次为待确认、渠道已确认、部分回款、已结清。')
ON DUPLICATE KEY UPDATE content = VALUES(content);

-- 文档 3 切片
INSERT INTO policy_chunk (id, document_id, chunk_index, content) VALUES
 (7, 3, 0, '云栖谷生态旅游区开放时间为每日 08:00 至 17:30，夜游专场票入园时间为 18:30 之后。观光车运营时间为 08:30 至 17:00，亲子联票含观光车往返，可凭票在园内各站点上下车。'),
 (8, 3, 1, '儿童票适用身高区间为 1.2 米（含）至 1.5 米（不含）；1.2 米以下儿童免票，须由成人陪同且每名成人限带一名免票儿童。优待票适用于 60 周岁以上老人、全日制学生及现役军人，入园时须出示有效证件。'),
 (9, 3, 2, '云栖谷成人票票面价 128 元，儿童票 64 元，优待票 88 元，亲子联票 288 元，夜游专场票 78 元。渠道分销价由平台与渠道商另行约定，不得低于面价的 80%。')
ON DUPLICATE KEY UPDATE content = VALUES(content);

-- 文档 4 切片
INSERT INTO policy_chunk (id, document_id, chunk_index, content) VALUES
 (10, 4, 0, '问：下单后多久出票？答：模拟支付成功后系统立即出票，票码以短信形式发送至游客预留手机号，同时可在订单详情中查看。若支付后 10 分钟仍未出票，请联系平台运营核查支付流水。'),
 (11, 4, 1, '问：待支付订单会保留多久？答：系统默认保留 30 分钟，超时后由定时任务自动取消并释放锁定的库存。超时参数可在系统管理-参数配置中调整。'),
 (12, 4, 2, '问：票码可以重复使用吗？答：不可以。每张票码唯一且仅在游玩日期当日有效，核销后状态变更为已核销，重复核销时系统会提示票码已使用。票码共 22 位，末位为 Luhn 校验位，用于防止手工伪造。')
ON DUPLICATE KEY UPDATE content = VALUES(content);

-- ---------------------------------------------------------------------
-- 7. 演示订单 / 明细 / 票码 / 支付流水
--    所有日期相对 CURDATE()/NOW() 生成，任何时候执行都是「最近」的演示数据；
--    票码校验位由 fn_luhn() 实时计算，随游玩日期变化依然有效。
-- ---------------------------------------------------------------------

SET @today = CURDATE();

-- 7.0 Luhn 校验位函数（幂等重建；M3 出票时 Java 侧实现同一算法）
--     注意: 函数体含分号, 必须用 DELIMITER 包裹, 只能用 mysql 客户端(source/<)执行
DROP FUNCTION IF EXISTS fn_luhn;
DELIMITER $$
CREATE FUNCTION fn_luhn(p_body CHAR(21)) RETURNS CHAR(1) DETERMINISTIC
BEGIN
  DECLARE i INT DEFAULT 1;
  DECLARE n INT DEFAULT CHAR_LENGTH(p_body);
  DECLARE total INT DEFAULT 0;
  DECLARE d INT;
  WHILE i <= n DO
    SET d = CAST(SUBSTRING(p_body, i, 1) AS UNSIGNED);
    IF (n - i + 2) % 2 = 0 THEN
      SET d = d * 2;
      IF d > 9 THEN SET d = d - 9; END IF;
    END IF;
    SET total = total + d;
    SET i = i + 1;
  END WHILE;
  RETURN CAST((10 - (total % 10)) % 10 AS CHAR);
END$$
DELIMITER ;

-- 7.1 订单主表
INSERT INTO distribution_order
 (id, order_no, channel_id, total_amount, refund_amount, status,
  pay_time, cancel_time, finish_time, remark,
  refund_reason, refund_apply_time, refund_audit_time, refund_auditor_id, refund_audit_remark, create_time)
VALUES
 (1, CONCAT('TDS', DATE_FORMAT(DATE_ADD(@today, INTERVAL 3 DAY), '%Y%m%d'), '000001'), 1, 326.40, 0.00, 1,
  DATE_SUB(NOW(), INTERVAL 2 DAY), NULL, NULL, '已支付并出票, 待游玩日核销',
  NULL, NULL, NULL, NULL, NULL, DATE_SUB(NOW(), INTERVAL 2 DAY)),
 (2, CONCAT('TDS', DATE_FORMAT(DATE_SUB(@today, INTERVAL 10 DAY), '%Y%m%d'), '000002'), 1, 489.60, 0.00, 3,
  DATE_SUB(NOW(), INTERVAL 12 DAY), NULL, DATE_SUB(NOW(), INTERVAL 10 DAY), '游玩日已过, 全部票码核销完成',
  NULL, NULL, NULL, NULL, NULL, DATE_SUB(NOW(), INTERVAL 12 DAY)),
 (3, CONCAT('TDS', DATE_FORMAT(DATE_ADD(@today, INTERVAL 7 DAY), '%Y%m%d'), '000003'), 2, 695.20, 0.00, 0,
  NULL, NULL, NULL, '渠道商下单待支付(演示超时取消用例)',
  NULL, NULL, NULL, NULL, NULL, DATE_SUB(NOW(), INTERVAL 12 MINUTE)),
 (4, CONCAT('TDS', DATE_FORMAT(DATE_ADD(@today, INTERVAL 5 DAY), '%Y%m%d'), '000004'), 2, 344.96, 344.96, 6,
  DATE_SUB(NOW(), INTERVAL 4 DAY), NULL, NULL, '游客行程变更, 已审核通过并账面退款',
  '游客行程变更, 申请全额退款', DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY), 2, '符合游玩日前一日18:00前退票规则, 同意退款', DATE_SUB(NOW(), INTERVAL 4 DAY)),
 (5, CONCAT('TDS', DATE_FORMAT(DATE_ADD(@today, INTERVAL 1 DAY), '%Y%m%d'), '000005'), 1, 1009.80, 0.00, 2,
  DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, NULL, '6张票中已核销2张, 剩余待核销',
  NULL, NULL, NULL, NULL, NULL, DATE_SUB(NOW(), INTERVAL 1 DAY))
ON DUPLICATE KEY UPDATE total_amount = VALUES(total_amount), status = VALUES(status),
  pay_time = VALUES(pay_time), refund_reason = VALUES(refund_reason), refund_auditor_id = VALUES(refund_auditor_id);

-- 7.2 订单明细（unit_price 为下单时的渠道分销价快照）
INSERT INTO order_item
 (id, order_id, product_id, product_name, travel_date, quantity, unit_price, subtotal, refunded_qty)
VALUES
 (1, 1, 1, '云栖谷成人票', DATE_ADD(@today, INTERVAL 3 DAY), 3, 108.80, 326.40, 0),
 (2, 2, 4, '云栖谷亲子联票', DATE_SUB(@today, INTERVAL 10 DAY), 2, 244.80, 489.60, 0),
 (3, 3, 6, '青峦山成人票', DATE_ADD(@today, INTERVAL 7 DAY), 5, 139.04, 695.20, 0),
 (4, 4, 11, '碧海湖滨成人票', DATE_ADD(@today, INTERVAL 5 DAY), 4, 86.24, 344.96, 4),
 (5, 5, 14, '碧海水上项目联票', DATE_ADD(@today, INTERVAL 1 DAY), 6, 168.30, 1009.80, 0)
ON DUPLICATE KEY UPDATE product_name = VALUES(product_name), quantity = VALUES(quantity),
  unit_price = VALUES(unit_price), subtotal = VALUES(subtotal), refunded_qty = VALUES(refunded_qty);

-- 7.3 票码（22 位纯数字: 渠道2+产品4+游玩日8+明细3+票序4 = 21 位主体 + 1 位 Luhn 校验位）
--     待支付订单(状态0)尚未出票，不生成票码
--     注: 同样规避 CTE + ON DUPLICATE 的解析限制，票序用 1~20 常量派生表。
INSERT INTO ticket_code
 (ticket_code, order_id, order_item_id, channel_id, product_id, travel_date, status, verify_time, verify_user_id)
SELECT
  CONCAT(LPAD(o.channel_id, 2, '0'),
         LPAD(oi.product_id, 4, '0'),
         DATE_FORMAT(oi.travel_date, '%Y%m%d'),
         LPAD(oi.id, 3, '0'),
         LPAD(s.n, 4, '0'),
         fn_luhn(CONCAT(LPAD(o.channel_id, 2, '0'), LPAD(oi.product_id, 4, '0'),
                        DATE_FORMAT(oi.travel_date, '%Y%m%d'), LPAD(oi.id, 3, '0'), LPAD(s.n, 4, '0')))),
  o.id, oi.id, o.channel_id, oi.product_id, oi.travel_date,
  CASE o.id
    WHEN 2 THEN 1
    WHEN 4 THEN 2
    WHEN 5 THEN IF(s.n <= 2, 1, 0)
    ELSE 0
  END,
  CASE
    WHEN o.id = 2 THEN DATE_SUB(NOW(), INTERVAL 10 DAY)
    WHEN o.id = 5 AND s.n <= 2 THEN DATE_SUB(NOW(), INTERVAL 6 HOUR)
    ELSE NULL
  END,
  CASE WHEN (o.id = 2 OR (o.id = 5 AND s.n <= 2)) THEN 2 ELSE NULL END
FROM distribution_order o
JOIN order_item oi ON oi.order_id = o.id
CROSS JOIN (SELECT 1 n UNION ALL SELECT 2  UNION ALL SELECT 3  UNION ALL SELECT 4  UNION ALL SELECT 5
            UNION ALL SELECT 6  UNION ALL SELECT 7  UNION ALL SELECT 8  UNION ALL SELECT 9  UNION ALL SELECT 10
            UNION ALL SELECT 11 UNION ALL SELECT 12 UNION ALL SELECT 13 UNION ALL SELECT 14 UNION ALL SELECT 15
            UNION ALL SELECT 16 UNION ALL SELECT 17 UNION ALL SELECT 18 UNION ALL SELECT 19 UNION ALL SELECT 20) s
WHERE o.status <> 0 AND s.n <= oi.quantity
ON DUPLICATE KEY UPDATE status = VALUES(status), verify_time = VALUES(verify_time),
  verify_user_id = VALUES(verify_user_id);

-- 7.4 支付流水（1订单支付 / 2订单退款；订单3待支付无流水）
INSERT INTO payment_record (biz_type, biz_no, channel_id, amount, pay_way, pay_no, pay_time, remark)
SELECT v.biz_type, o.order_no, o.channel_id, v.amount, 1,
       CONCAT('PAY', DATE_FORMAT(v.pay_time, '%Y%m%d'), LPAD(o.id, 4, '0'), v.sn), v.pay_time, v.remark
FROM (
  SELECT 1 AS biz_type, 1 AS order_id, 326.40 AS amount, DATE_SUB(NOW(), INTERVAL 2 DAY) AS pay_time, '模拟支付成功' AS remark, '1' AS sn
  UNION ALL SELECT 1 AS biz_type, 2 AS order_id, 489.60 AS amount, DATE_SUB(NOW(), INTERVAL 12 DAY) AS pay_time, '模拟支付成功' AS remark, '1' AS sn
  UNION ALL SELECT 1 AS biz_type, 4 AS order_id, 344.96 AS amount, DATE_SUB(NOW(), INTERVAL 4 DAY) AS pay_time, '模拟支付成功' AS remark, '1' AS sn
  UNION ALL SELECT 2, 4, 344.96, DATE_SUB(NOW(), INTERVAL 3 DAY), '退款审核通过, 账面退款冲减应结', '2'
  UNION ALL SELECT 1 AS biz_type, 5 AS order_id, 1009.80 AS amount, DATE_SUB(NOW(), INTERVAL 1 DAY) AS pay_time, '模拟支付成功' AS remark, '1' AS sn
) v JOIN distribution_order o ON o.id = v.order_id
ON DUPLICATE KEY UPDATE amount = VALUES(amount), remark = VALUES(remark);

-- 7.5 回填库存占用（对应演示订单的锁定量/已售量）
UPDATE ticket_stock SET sold_qty   = 3 WHERE product_id = 1  AND travel_date = DATE_ADD(@today, INTERVAL 3 DAY);
UPDATE ticket_stock SET sold_qty   = 2 WHERE product_id = 4  AND travel_date = DATE_SUB(@today, INTERVAL 10 DAY);
UPDATE ticket_stock SET locked_qty = 5 WHERE product_id = 6  AND travel_date = DATE_ADD(@today, INTERVAL 7 DAY);
UPDATE ticket_stock SET sold_qty   = 6 WHERE product_id = 14 AND travel_date = DATE_ADD(@today, INTERVAL 1 DAY);
-- 订单4已退款, 库存已释放, 产品11 对应日期 sold_qty 保持 0

-- =====================================================================
-- 执行后自检（期望: scenic=3, product=15, channel=10, price=150, stock=1350,
--               document=4, chunk=12, order=5, item=5, code=15, pay=5, snapshot=0）
-- 注: pay=5 指 4 笔订单支付(订单1/2/4/5) + 1 笔订单4退款; 订单3待支付无流水。
--     snapshot 由 M2 的 StockSnapshotJob 生成, M0 阶段为 0。
-- =====================================================================
-- SELECT (SELECT COUNT(*) FROM scenic_spot) a, (SELECT COUNT(*) FROM ticket_product) b,
--        (SELECT COUNT(*) FROM channel) c, (SELECT COUNT(*) FROM product_channel_price) d,
--        (SELECT COUNT(*) FROM ticket_stock) e, (SELECT COUNT(*) FROM policy_document) f,
--        (SELECT COUNT(*) FROM policy_chunk) g, (SELECT COUNT(*) FROM distribution_order) h,
--        (SELECT COUNT(*) FROM order_item) i, (SELECT COUNT(*) FROM ticket_code) j,
--        (SELECT COUNT(*) FROM payment_record) k;
