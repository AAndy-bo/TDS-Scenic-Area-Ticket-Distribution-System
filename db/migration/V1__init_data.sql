-- =====================================================================
-- TDS 种子数据 V1 —— 结构数据（系统运行必需）
-- 依赖: V1__init.sql 已执行
-- 幂等: 可重复执行（ON DUPLICATE KEY UPDATE / WHERE NOT EXISTS）
-- 内容: 3 内置角色 / 2 演示渠道商 / 3 类账号(平台管理员·运营·渠道商) / 系统配置
-- 说明: 渠道商账号必须绑定 channel，故这里预置 2 个渠道，
--       既满足 T03(越权403) 又满足 T04(渠道数据隔离) 的双账号要求；
--       其余 8 个渠道属演示数据，放在 V2__demo_data.sql。
-- =====================================================================

USE ticket_distribution;

-- ---------------------------------------------------------------------
-- 1. 内置角色（运行期不增删，id 固定）
-- ---------------------------------------------------------------------
INSERT INTO sys_role (id, role_code, role_name, remark) VALUES
 (1, 'ADMIN',    '系统管理员',   '平台运维者'),
 (2, 'OPERATOR', '景区运营人员', '平台业务方'),
 (3, 'CHANNEL',  '渠道商用户',   '分销方')
ON DUPLICATE KEY UPDATE role_name = VALUES(role_name), remark = VALUES(remark);

-- ---------------------------------------------------------------------
-- 2. 演示渠道商（id=1、2，供渠道商账号绑定；其余 8 个在 V2）
-- ---------------------------------------------------------------------
INSERT INTO channel (id, channel_name, contact_name, contact_phone, license_no, settle_type, status) VALUES
 (1, '云途国际旅行社',   '陈静', '13800138001', '91310000MA1FL0012X', 2, 1),
 (2, '锦程票务分销平台', '刘洋', '13800138002', '91310000MA1FL0034Y', 1, 1)
ON DUPLICATE KEY UPDATE contact_name = VALUES(contact_name), status = VALUES(status);

-- ---------------------------------------------------------------------
-- 3. 初始账号（BCrypt 密文，强度 10）
--    admin     / admin123   平台管理员
--    operator  / op123456   景区运营
--    channel01 / ch123456   渠道商(云途国际旅行社)
--    channel02 / ch123456   渠道商(锦程票务分销平台) —— 用于 T04 数据隔离比对
-- ---------------------------------------------------------------------
INSERT INTO sys_user (id, username, password, real_name, phone, status, channel_id) VALUES
 (1, 'admin',     '$2a$10$N17TDsNNAgrkoDCs/aA4GezsME4Nq684jfCM9Mk6QSTeXL5gOKZf6', '系统管理员', '13900139001', 1, NULL),
 (2, 'operator',  '$2a$10$HLHovQa4DGsQweOIMNScw.fTo27HxAZmJCOr9P2WsVzuBzqx0.dgy', '张运营',     '13900139002', 1, NULL),
 (3, 'channel01', '$2a$10$nfwXEtSo6aM1VlJKICSjA.Mza4wjIUhWYTYMwzOc3EbmpsYd8Qlrq', '陈静',       '13800138001', 1, 1),
 (4, 'channel02', '$2a$10$nfwXEtSo6aM1VlJKICSjA.Mza4wjIUhWYTYMwzOc3EbmpsYd8Qlrq', '刘洋',       '13800138002', 1, 2)
ON DUPLICATE KEY UPDATE password = VALUES(password), real_name = VALUES(real_name), channel_id = VALUES(channel_id);

INSERT INTO sys_user_role (user_id, role_id) VALUES (1,1),(2,2),(3,3),(4,3)
ON DUPLICATE KEY UPDATE user_id = VALUES(user_id);

-- ---------------------------------------------------------------------
-- 4. 系统配置（运行期可在「系统管理-参数配置」调整；缺失时代码用兜底值）
-- ---------------------------------------------------------------------
INSERT INTO sys_config (config_key, config_value, remark) VALUES
 ('order.pay_timeout_minutes', '30',  '待支付订单超时分钟数(OrderTimeoutJob)'),
 ('stock.plan_days',           '90',  '库存计划默认生成天数'),
 ('stock.snapshot_enabled',    '1',   '是否启用每日库存快照(StockSnapshotJob)'),
 ('ai.rag.top_k',              '4',   'RAG 检索条数'),
 ('ai.rag.score_threshold',    '0.4', 'RAG 相似度阈值(低于则判为未命中)'),
 ('ai.llm.model',              'qwen2.5:7b-instruct', 'Ollama 模型名(按机器实测可降级 3b)'),
 ('ai.embed.model',            'nomic-embed-text',    'Embedding 模型名'),
 ('ai.nlquery.sql_timeout_ms', '5000','NL2SQL 执行超时(只读账号)'),
 ('ai.nlquery.max_rows',       '200', 'NL2SQL 最大返回行(强制 LIMIT)')
ON DUPLICATE KEY UPDATE remark = VALUES(remark);

-- =====================================================================
-- 执行后自检（期望: role=3, channel=2, user=4, config=9）
-- =====================================================================
-- SELECT (SELECT COUNT(*) FROM sys_role)   AS role_cnt,
--        (SELECT COUNT(*) FROM channel)    AS channel_cnt,
--        (SELECT COUNT(*) FROM sys_user)   AS user_cnt,
--        (SELECT COUNT(*) FROM sys_config) AS config_cnt;
