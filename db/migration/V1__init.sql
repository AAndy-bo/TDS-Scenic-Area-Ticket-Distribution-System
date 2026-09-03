-- =====================================================================
-- TDS 景区门票分销系统 V1 初始化脚本（可重复执行）
-- 数据库: ticket_distribution  字符集: utf8mb4
-- 规格书依据: 第 5 章 数据库设计（26 张表）
-- 说明: 规格书 5.1 表清单列 25 张，缺 stock_daily_snapshot；
--       但 4.3.2 要求"每日快照写 diff 字段"、6.3.4 有 GET /api/stock/snapshot/page、
--       7.3.4 前端有"每日快照"Tab，三处需要该功能，故补本表（第 26 张）。
-- =====================================================================

CREATE DATABASE IF NOT EXISTS ticket_distribution DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE ticket_distribution;

-- ---------------------------------------------------------------------
-- 1. 系统权限组
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_role (
  id          BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  role_code   VARCHAR(32)  NOT NULL COMMENT '角色编码 ADMIN/OPERATOR/CHANNEL',
  role_name   VARCHAR(50)  NOT NULL COMMENT '角色名称',
  remark      VARCHAR(200) NULL COMMENT '备注',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_role_code (role_code)
) ENGINE=InnoDB COMMENT='角色表';

CREATE TABLE IF NOT EXISTS sys_user (
  id          BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  username    VARCHAR(50)  NOT NULL COMMENT '登录名',
  password    VARCHAR(100) NOT NULL COMMENT 'BCrypt密文',
  real_name   VARCHAR(50)  NULL COMMENT '姓名',
  phone       VARCHAR(20)  NULL COMMENT '手机号',
  status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1启用 0禁用',
  channel_id  BIGINT       NULL COMMENT '渠道商用户所属渠道, 平台用户为NULL',
  deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_username (username)
) ENGINE=InnoDB COMMENT='系统用户';

CREATE TABLE IF NOT EXISTS sys_user_role (
  id      BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  user_id BIGINT NOT NULL,
  role_id BIGINT NOT NULL,
  UNIQUE KEY uk_user_role (user_id, role_id),
  KEY idx_role (role_id)
) ENGINE=InnoDB COMMENT='用户角色关系';

CREATE TABLE IF NOT EXISTS sys_config (
  id           BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  config_key   VARCHAR(100) NOT NULL COMMENT '配置键',
  config_value VARCHAR(500) NOT NULL COMMENT '配置值',
  remark       VARCHAR(200) NULL COMMENT '说明',
  update_time  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_config_key (config_key)
) ENGINE=InnoDB COMMENT='系统配置';

-- ---------------------------------------------------------------------
-- 2. 渠道
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS channel (
  id            BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  channel_name  VARCHAR(100) NOT NULL COMMENT '渠道商名称',
  contact_name  VARCHAR(50)  NOT NULL COMMENT '联系人',
  contact_phone VARCHAR(20)  NOT NULL COMMENT '联系电话',
  license_no    VARCHAR(50)  NULL COMMENT '营业执照号',
  settle_type   TINYINT      NOT NULL DEFAULT 1 COMMENT '结算方式 1预付 2月结',
  status        TINYINT      NOT NULL DEFAULT 0 COMMENT '0待审核 1正常 2驳回 3冻结',
  reject_reason VARCHAR(200) NULL COMMENT '驳回理由',
  deleted       TINYINT      NOT NULL DEFAULT 0,
  create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_channel_name (channel_name),
  KEY idx_status (status)
) ENGINE=InnoDB COMMENT='渠道商';

-- ---------------------------------------------------------------------
-- 3. 产品组
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS scenic_spot (
  id          BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  spot_name   VARCHAR(100) NOT NULL COMMENT '景区名称',
  province    VARCHAR(50)  NULL,
  city        VARCHAR(50)  NULL,
  address     VARCHAR(200) NULL,
  description TEXT         NULL COMMENT '简介',
  status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1上架 0下架',
  deleted     TINYINT      NOT NULL DEFAULT 0,
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_spot_name (spot_name)
) ENGINE=InnoDB COMMENT='景区';

CREATE TABLE IF NOT EXISTS ticket_product (
  id                  BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  spot_id             BIGINT        NOT NULL COMMENT '所属景区(逻辑外键)',
  product_name        VARCHAR(100)  NOT NULL COMMENT '产品名',
  product_type        TINYINT       NOT NULL DEFAULT 1 COMMENT '1成人票 2儿童票 3优惠票 4联票',
  face_price          DECIMAL(12,2) NOT NULL COMMENT '票面价',
  valid_days          INT           NOT NULL DEFAULT 1 COMMENT '游玩日期起有效期天数',
  refund_policy_text  TEXT          NULL COMMENT '退改规则摘要(与知识库一致)',
  description         TEXT          NULL COMMENT '产品简介',
  status              TINYINT       NOT NULL DEFAULT 0 COMMENT '0下架 1上架',
  deleted             TINYINT       NOT NULL DEFAULT 0,
  create_time         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_spot (spot_id),
  KEY idx_status_type (status, product_type)
) ENGINE=InnoDB COMMENT='门票产品';

CREATE TABLE IF NOT EXISTS product_channel_price (
  id          BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  product_id  BIGINT        NOT NULL,
  channel_id  BIGINT        NOT NULL,
  price       DECIMAL(12,2) NOT NULL COMMENT '分销价(<=票面价, 业务层校验)',
  start_date  DATE          NOT NULL COMMENT '生效开始',
  end_date    DATE          NOT NULL COMMENT '生效结束',
  status      TINYINT       NOT NULL DEFAULT 1 COMMENT '1生效 0停用',
  create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_pc_start (product_id, channel_id, start_date),
  KEY idx_channel (channel_id)
) ENGINE=InnoDB COMMENT='渠道分销价';

-- ---------------------------------------------------------------------
-- 4. 库存组
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ticket_stock (
  id          BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  product_id  BIGINT NOT NULL,
  travel_date DATE   NOT NULL COMMENT '游玩日期',
  total_qty   INT    NOT NULL DEFAULT 0 COMMENT '计划总量',
  locked_qty  INT    NOT NULL DEFAULT 0 COMMENT '锁定(待支付占用)',
  sold_qty    INT    NOT NULL DEFAULT 0 COMMENT '已售(已支付)',
  version     INT    NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_product_date (product_id, travel_date)
) ENGINE=InnoDB COMMENT='日历库存';

CREATE TABLE IF NOT EXISTS stock_sync_log (
  id          BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  product_id  BIGINT      NOT NULL,
  travel_date DATE        NOT NULL,
  change_type TINYINT     NOT NULL COMMENT '1下单锁定 2支付扣减 3取消释放 4退款释放 5手动调整 6计划生成',
  change_qty  INT         NOT NULL COMMENT '变更数量(带方向)',
  before_qty  INT         NOT NULL COMMENT '变更前可售',
  after_qty   INT         NOT NULL COMMENT '变更后可售',
  biz_no      VARCHAR(50) NULL COMMENT '关联单号(订单号/手工)',
  operator_id BIGINT      NULL COMMENT '操作人',
  remark      VARCHAR(200) NULL,
  create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_pt (product_id, travel_date),
  KEY idx_biz (biz_no)
) ENGINE=InnoDB COMMENT='库存变更流水';

CREATE TABLE IF NOT EXISTS stock_daily_snapshot (
  id            BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  product_id    BIGINT NOT NULL COMMENT '产品ID',
  snapshot_date DATE   NOT NULL COMMENT '快照日期(StockSnapshotJob 每日生成)',
  total_qty     INT    NOT NULL DEFAULT 0 COMMENT '当日计划总量',
  locked_qty    INT    NOT NULL DEFAULT 0 COMMENT '当日期末锁定量',
  sold_qty      INT    NOT NULL DEFAULT 0 COMMENT '当日期末已售量',
  available_qty INT    NOT NULL DEFAULT 0 COMMENT '当日期末可售=total-locked-sold',
  diff_total    INT    NOT NULL DEFAULT 0 COMMENT '较上一日快照 total 变化量',
  diff_sold     INT    NOT NULL DEFAULT 0 COMMENT '较上一日快照 sold 变化量(当日销量)',
  diff_available INT   NOT NULL DEFAULT 0 COMMENT '较上一日快照 available 变化量',
  create_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_product_snapshot_date (product_id, snapshot_date),
  KEY idx_snapshot_date (snapshot_date)
) ENGINE=InnoDB COMMENT='库存每日快照(规格书4.3.2 StockSnapshotJob落点, 6.3.4/7.3.4 快照查询数据源)';

-- ---------------------------------------------------------------------
-- 5. 订单组
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS distribution_order (
  id           BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  order_no     VARCHAR(32)   NOT NULL COMMENT '订单号 TDS+yyyyMMdd+6位序列',
  channel_id   BIGINT        NOT NULL,
  total_amount DECIMAL(12,2) NOT NULL COMMENT '订单总额=Σ明细',
  refund_amount DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '累计退款额',
  status       TINYINT       NOT NULL DEFAULT 0 COMMENT '0待支付 1已出票 2部分核销 3已完成 4已取消 5退款中 6已退款',
  pay_time     DATETIME      NULL,
  cancel_time  DATETIME      NULL,
  finish_time  DATETIME      NULL,
  remark       VARCHAR(200)  NULL,
  -- 退款审核(规格书 6.3.3 PUT /order/refund/{recordId}/audit 的落点，recordId 取本表 id)
  refund_reason  VARCHAR(500)  NULL COMMENT '退款原因(渠道商申请时填写)',
  refund_apply_time DATETIME  NULL COMMENT '退款申请时间',
  refund_audit_time DATETIME  NULL COMMENT '退款审核时间',
  refund_auditor_id BIGINT    NULL COMMENT '审核人(平台运营)',
  refund_audit_remark VARCHAR(200) NULL COMMENT '审核意见(驳回时必填)',
  deleted      TINYINT       NOT NULL DEFAULT 0,
  create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_order_no (order_no),
  KEY idx_channel_status (channel_id, status),
  KEY idx_create_time (create_time),
  KEY idx_pay_time (pay_time)
) ENGINE=InnoDB COMMENT='分销订单主表';

CREATE TABLE IF NOT EXISTS order_item (
  id           BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  order_id     BIGINT        NOT NULL,
  product_id   BIGINT        NOT NULL,
  product_name VARCHAR(100)  NOT NULL COMMENT '产品名快照',
  travel_date  DATE          NOT NULL,
  quantity     INT           NOT NULL,
  unit_price   DECIMAL(12,2) NOT NULL COMMENT '渠道价快照',
  subtotal     DECIMAL(12,2) NOT NULL,
  refunded_qty INT           NOT NULL DEFAULT 0,
  create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_order (order_id),
  KEY idx_pt (product_id, travel_date)
) ENGINE=InnoDB COMMENT='订单明细';

CREATE TABLE IF NOT EXISTS ticket_code (
  id             BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  ticket_code    VARCHAR(32) NOT NULL COMMENT '22位票码(含Luhn校验位)',
  order_id       BIGINT      NOT NULL,
  order_item_id  BIGINT      NOT NULL,
  channel_id     BIGINT      NOT NULL COMMENT '冗余加速渠道查询',
  product_id     BIGINT      NOT NULL COMMENT '冗余自明细',
  travel_date    DATE        NOT NULL COMMENT '冗余自明细,核销校验用',
  status         TINYINT     NOT NULL DEFAULT 0 COMMENT '0未使用 1已核销 2已作废',
  verify_time    DATETIME    NULL,
  verify_user_id BIGINT      NULL,
  create_time    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_code (ticket_code),
  KEY idx_order_item (order_item_id),
  KEY idx_travel_status (travel_date, status)
) ENGINE=InnoDB COMMENT='票码';

-- ---------------------------------------------------------------------
-- 6. 结算组
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS settlement_bill (
  id              BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  bill_no         VARCHAR(32)   NOT NULL COMMENT 'STL+yyyyMMdd+渠道id+序号',
  channel_id      BIGINT        NOT NULL,
  period_start    DATE          NOT NULL COMMENT '账期开始',
  period_end      DATE          NOT NULL COMMENT '账期结束',
  sales_amount    DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '应结销售额',
  refund_amount   DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '退款冲减',
  adjust_amount   DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '调整项',
  payable_amount  DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '应结=销售-退款+调整',
  paid_amount     DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '累计回款',
  status          TINYINT       NOT NULL DEFAULT 0 COMMENT '0待确认 1渠道已确认 2部分回款 3已结清',
  confirm_time    DATETIME      NULL,
  create_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_bill_no (bill_no),
  UNIQUE KEY uk_channel_period (channel_id, period_start, period_end),
  KEY idx_status (status)
) ENGINE=InnoDB COMMENT='结算单';

CREATE TABLE IF NOT EXISTS settlement_detail (
  id          BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  bill_id     BIGINT        NOT NULL,
  detail_type TINYINT       NOT NULL COMMENT '1销售 2退款 3调整',
  order_id    BIGINT        NULL COMMENT '销售/退款关联订单',
  amount      DECIMAL(12,2) NOT NULL,
  diff_flag   TINYINT       NOT NULL DEFAULT 0 COMMENT '对账差异标记',
  diff_reason VARCHAR(200)  NULL,
  remark      VARCHAR(200)  NULL,
  create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_bill (bill_id)
) ENGINE=InnoDB COMMENT='结算明细';

CREATE TABLE IF NOT EXISTS payment_record (
  id          BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  biz_type    TINYINT       NOT NULL COMMENT '1订单支付 2订单退款 3结算回款',
  biz_no      VARCHAR(32)   NOT NULL COMMENT '订单号或结算单号',
  channel_id  BIGINT        NOT NULL,
  amount      DECIMAL(12,2) NOT NULL,
  pay_way     TINYINT       NOT NULL COMMENT '1模拟支付 2对公转账',
  pay_no      VARCHAR(50)   NOT NULL COMMENT '流水号',
  pay_time    DATETIME      NOT NULL,
  remark      VARCHAR(200)  NULL,
  create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_pay_no (pay_no),
  KEY idx_biz (biz_type, biz_no)
) ENGINE=InnoDB COMMENT='支付/回款流水';

-- ---------------------------------------------------------------------
-- 7. 知识库组
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS policy_document (
  id                 BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  doc_title          VARCHAR(100) NOT NULL,
  doc_type           TINYINT      NOT NULL DEFAULT 1 COMMENT '1票务政策 2退改规则 3常见问题',
  related_product_id BIGINT       NULL COMMENT '可关联特定产品',
  file_name          VARCHAR(200) NOT NULL COMMENT '原始文件名',
  file_path          VARCHAR(300) NOT NULL COMMENT '存储路径 uploads/policy/',
  file_size          INT          NULL COMMENT '字节',
  chunk_count        INT          NOT NULL DEFAULT 0,
  status             TINYINT      NOT NULL DEFAULT 0 COMMENT '0待解析 1已生效 2解析失败 3已停用',
  fail_reason        VARCHAR(300) NULL,
  deleted            TINYINT      NOT NULL DEFAULT 0,
  create_time        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_type_status (doc_type, status)
) ENGINE=InnoDB COMMENT='政策文档';

CREATE TABLE IF NOT EXISTS policy_chunk (
  id          BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  document_id BIGINT       NOT NULL,
  chunk_index INT          NOT NULL,
  content     TEXT         NOT NULL COMMENT '约500字,重叠50字',
  vector_id   VARCHAR(64)  NULL COMMENT 'ChromaDB 内 id',
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_doc (document_id)
) ENGINE=InnoDB COMMENT='文档切片';

-- ---------------------------------------------------------------------
-- 8. AI 组
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ai_chat_session (
  id            BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  session_no    VARCHAR(40)  NOT NULL,
  user_id       BIGINT       NOT NULL,
  title         VARCHAR(100) NULL COMMENT '取首问前20字',
  message_count INT          NOT NULL DEFAULT 0,
  create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_session_no (session_no),
  KEY idx_user (user_id)
) ENGINE=InnoDB COMMENT='智能客服会话';

CREATE TABLE IF NOT EXISTS ai_chat_message (
  id              BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  session_id      BIGINT       NOT NULL,
  role            TINYINT      NOT NULL COMMENT '1用户 2助手',
  content         TEXT         NOT NULL,
  source_doc_ids  VARCHAR(500) NULL COMMENT 'RAG命中来源文档id列表',
  retrieve_score  DECIMAL(5,3) NULL COMMENT '最高相似度',
  create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_session (session_id)
) ENGINE=InnoDB COMMENT='智能客服消息';

CREATE TABLE IF NOT EXISTS ai_query_log (
  id             BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  user_id        BIGINT       NOT NULL,
  question       VARCHAR(500) NOT NULL,
  generated_sql  TEXT         NULL,
  sql_valid      TINYINT      NOT NULL DEFAULT 0 COMMENT '0校验未通过 1通过',
  exec_status    TINYINT      NOT NULL DEFAULT 0 COMMENT '0未执行 1成功 2失败/超时',
  row_count      INT          NULL,
  answer_text    TEXT         NULL COMMENT 'LLM解读',
  cost_ms        INT          NULL,
  create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB COMMENT='NL2SQL问数日志';

CREATE TABLE IF NOT EXISTS ai_analysis_report (
  id                BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  user_id           BIGINT       NOT NULL,
  title             VARCHAR(100) NULL,
  stat_range_start  DATE         NOT NULL,
  stat_range_end    DATE         NOT NULL,
  dimension         VARCHAR(50)  NOT NULL COMMENT 'channel/product/date',
  stat_data         JSON         NULL COMMENT '聚合统计快照',
  report_text       MEDIUMTEXT   NULL,
  status            TINYINT      NOT NULL DEFAULT 0 COMMENT '0生成中 1完成 2失败',
  cost_ms           INT          NULL,
  create_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_user (user_id),
  KEY idx_range (stat_range_start, stat_range_end)
) ENGINE=InnoDB COMMENT='AI分析报告';

-- ---------------------------------------------------------------------
-- 9. 日志组
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_operation_log (
  id          BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  user_id     BIGINT       NULL,
  username    VARCHAR(50)  NULL,
  module      VARCHAR(50)  NULL,
  operation   VARCHAR(100) NULL,
  method      VARCHAR(200) NULL COMMENT '类名.方法',
  params      TEXT         NULL COMMENT '脱敏后入参',
  result_code TINYINT      NULL,
  ip          VARCHAR(50)  NULL,
  cost_ms     INT          NULL,
  create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user_time (user_id, create_time)
) ENGINE=InnoDB COMMENT='操作日志';

CREATE TABLE IF NOT EXISTS sys_login_log (
  id          BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  username    VARCHAR(50) NULL,
  login_type  TINYINT     NOT NULL COMMENT '1登录 2登出',
  success     TINYINT     NOT NULL,
  ip          VARCHAR(50) NULL,
  msg         VARCHAR(200) NULL,
  create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_username_time (username, create_time)
) ENGINE=InnoDB COMMENT='登录日志';

CREATE TABLE IF NOT EXISTS sys_job_log (
  id          BIGINT AUTO_INCREMENT COMMENT '主键' PRIMARY KEY,
  job_name    VARCHAR(50) NOT NULL COMMENT 'settleBill/stockSnapshot/orderTimeout',
  biz_date    DATE        NOT NULL,
  status      TINYINT     NOT NULL COMMENT '1成功 2失败 3有差异',
  detail      VARCHAR(500) NULL,
  cost_ms     INT         NULL,
  create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_job_date (job_name, biz_date)
) ENGINE=InnoDB COMMENT='定时任务日志';

-- =====================================================================
-- 说明: 本文件只建表结构, 可重复执行。
--   种子数据已拆为两个文件, 按序执行:
--     V1__init_data.sql  结构数据(角色/账号/系统配置) - 系统运行必需
--     V2__demo_data.sql  演示数据(景区/产品/渠道/库存/订单) - 答辩演示与压测用, 可重复重置
-- 执行顺序: V1__init.sql -> V1__init_data.sql -> V2__demo_data.sql
-- =====================================================================
