-- MySQL dump 10.13  Distrib 8.0.33, for Win64 (x86_64)
--
-- Host: localhost    Database: ticket_distribution
-- ------------------------------------------------------
-- Server version	8.0.33

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `ai_analysis_report`
--

DROP TABLE IF EXISTS `ai_analysis_report`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_analysis_report` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `user_id` bigint NOT NULL,
  `title` varchar(100) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `stat_range_start` date NOT NULL,
  `stat_range_end` date NOT NULL,
  `dimension` varchar(50) COLLATE utf8mb4_general_ci NOT NULL COMMENT 'channel/product/date',
  `stat_data` json DEFAULT NULL COMMENT '鑱氬悎缁熻?蹇?収',
  `report_text` mediumtext COLLATE utf8mb4_general_ci,
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0鐢熸垚涓?1瀹屾垚 2澶辫触',
  `cost_ms` int DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user` (`user_id`),
  KEY `idx_range` (`stat_range_start`,`stat_range_end`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='AI鍒嗘瀽鎶ュ憡';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `ai_analysis_report`
--

LOCK TABLES `ai_analysis_report` WRITE;
/*!40000 ALTER TABLE `ai_analysis_report` DISABLE KEYS */;
/*!40000 ALTER TABLE `ai_analysis_report` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `ai_chat_message`
--

DROP TABLE IF EXISTS `ai_chat_message`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_chat_message` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `session_id` bigint NOT NULL,
  `role` tinyint NOT NULL COMMENT '1鐢ㄦ埛 2鍔╂墜',
  `content` text COLLATE utf8mb4_general_ci NOT NULL,
  `source_doc_ids` varchar(500) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT 'RAG鍛戒腑鏉ユ簮鏂囨。id鍒楄〃',
  `retrieve_score` decimal(5,3) DEFAULT NULL COMMENT '鏈?珮鐩镐技搴',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_session` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='鏅鸿兘瀹㈡湇娑堟伅';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `ai_chat_message`
--

LOCK TABLES `ai_chat_message` WRITE;
/*!40000 ALTER TABLE `ai_chat_message` DISABLE KEYS */;
/*!40000 ALTER TABLE `ai_chat_message` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `ai_chat_session`
--

DROP TABLE IF EXISTS `ai_chat_session`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_chat_session` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `session_no` varchar(40) COLLATE utf8mb4_general_ci NOT NULL,
  `user_id` bigint NOT NULL,
  `title` varchar(100) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '鍙栭?闂?墠20瀛',
  `message_count` int NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_session_no` (`session_no`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='鏅鸿兘瀹㈡湇浼氳瘽';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `ai_chat_session`
--

LOCK TABLES `ai_chat_session` WRITE;
/*!40000 ALTER TABLE `ai_chat_session` DISABLE KEYS */;
/*!40000 ALTER TABLE `ai_chat_session` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `ai_query_log`
--

DROP TABLE IF EXISTS `ai_query_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_query_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `user_id` bigint NOT NULL,
  `question` varchar(500) COLLATE utf8mb4_general_ci NOT NULL,
  `generated_sql` text COLLATE utf8mb4_general_ci,
  `sql_valid` tinyint NOT NULL DEFAULT '0' COMMENT '0鏍￠獙鏈??杩?1閫氳繃',
  `exec_status` tinyint NOT NULL DEFAULT '0' COMMENT '0鏈?墽琛?1鎴愬姛 2澶辫触/瓒呮椂',
  `row_count` int DEFAULT NULL,
  `answer_text` text COLLATE utf8mb4_general_ci COMMENT 'LLM瑙ｈ?',
  `cost_ms` int DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='NL2SQL闂?暟鏃ュ織';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `ai_query_log`
--

LOCK TABLES `ai_query_log` WRITE;
/*!40000 ALTER TABLE `ai_query_log` DISABLE KEYS */;
/*!40000 ALTER TABLE `ai_query_log` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `channel`
--

DROP TABLE IF EXISTS `channel`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `channel` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `channel_name` varchar(100) COLLATE utf8mb4_general_ci NOT NULL COMMENT '娓犻亾鍟嗗悕绉',
  `contact_name` varchar(50) COLLATE utf8mb4_general_ci NOT NULL COMMENT '鑱旂郴浜',
  `contact_phone` varchar(20) COLLATE utf8mb4_general_ci NOT NULL COMMENT '鑱旂郴鐢佃瘽',
  `license_no` varchar(50) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '钀ヤ笟鎵х収鍙',
  `settle_type` tinyint NOT NULL DEFAULT '1' COMMENT '缁撶畻鏂瑰紡 1棰勪粯 2鏈堢粨',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0寰呭?鏍?1姝ｅ父 2椹冲洖 3鍐荤粨',
  `reject_reason` varchar(200) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '椹冲洖鐞嗙敱',
  `deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_channel_name` (`channel_name`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='娓犻亾鍟';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `channel`
--

LOCK TABLES `channel` WRITE;
/*!40000 ALTER TABLE `channel` DISABLE KEYS */;
/*!40000 ALTER TABLE `channel` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `distribution_order`
--

DROP TABLE IF EXISTS `distribution_order`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `distribution_order` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `order_no` varchar(32) COLLATE utf8mb4_general_ci NOT NULL COMMENT '璁㈠崟鍙?TDS+yyyyMMdd+6浣嶅簭鍒',
  `channel_id` bigint NOT NULL,
  `total_amount` decimal(12,2) NOT NULL COMMENT '璁㈠崟鎬婚?=危鏄庣粏',
  `refund_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '绱??閫??棰',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0寰呮敮浠?1宸插嚭绁?2閮ㄥ垎鏍搁攢 3宸插畬鎴?4宸插彇娑?5閫??涓?6宸查?娆',
  `pay_time` datetime DEFAULT NULL,
  `cancel_time` datetime DEFAULT NULL,
  `finish_time` datetime DEFAULT NULL,
  `remark` varchar(200) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_channel_status` (`channel_id`,`status`),
  KEY `idx_create_time` (`create_time`),
  KEY `idx_pay_time` (`pay_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='鍒嗛攢璁㈠崟涓昏〃';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `distribution_order`
--

LOCK TABLES `distribution_order` WRITE;
/*!40000 ALTER TABLE `distribution_order` DISABLE KEYS */;
/*!40000 ALTER TABLE `distribution_order` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `order_item`
--

DROP TABLE IF EXISTS `order_item`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `order_item` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `order_id` bigint NOT NULL,
  `product_id` bigint NOT NULL,
  `product_name` varchar(100) COLLATE utf8mb4_general_ci NOT NULL COMMENT '浜у搧鍚嶅揩鐓',
  `travel_date` date NOT NULL,
  `quantity` int NOT NULL,
  `unit_price` decimal(12,2) NOT NULL COMMENT '娓犻亾浠峰揩鐓',
  `subtotal` decimal(12,2) NOT NULL,
  `refunded_qty` int NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order` (`order_id`),
  KEY `idx_pt` (`product_id`,`travel_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='璁㈠崟鏄庣粏';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `order_item`
--

LOCK TABLES `order_item` WRITE;
/*!40000 ALTER TABLE `order_item` DISABLE KEYS */;
/*!40000 ALTER TABLE `order_item` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `payment_record`
--

DROP TABLE IF EXISTS `payment_record`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payment_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `biz_type` tinyint NOT NULL COMMENT '1璁㈠崟鏀?粯 2璁㈠崟閫?? 3缁撶畻鍥炴?',
  `biz_no` varchar(32) COLLATE utf8mb4_general_ci NOT NULL COMMENT '璁㈠崟鍙锋垨缁撶畻鍗曞彿',
  `channel_id` bigint NOT NULL,
  `amount` decimal(12,2) NOT NULL,
  `pay_way` tinyint NOT NULL COMMENT '1妯℃嫙鏀?粯 2瀵瑰叕杞?处',
  `pay_no` varchar(50) COLLATE utf8mb4_general_ci NOT NULL COMMENT '娴佹按鍙',
  `pay_time` datetime NOT NULL,
  `remark` varchar(200) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pay_no` (`pay_no`),
  KEY `idx_biz` (`biz_type`,`biz_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='鏀?粯/鍥炴?娴佹按';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `payment_record`
--

LOCK TABLES `payment_record` WRITE;
/*!40000 ALTER TABLE `payment_record` DISABLE KEYS */;
/*!40000 ALTER TABLE `payment_record` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `policy_chunk`
--

DROP TABLE IF EXISTS `policy_chunk`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `policy_chunk` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `document_id` bigint NOT NULL,
  `chunk_index` int NOT NULL,
  `content` text COLLATE utf8mb4_general_ci NOT NULL COMMENT '绾?00瀛?閲嶅彔50瀛',
  `vector_id` varchar(64) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT 'ChromaDB 鍐?id',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_doc` (`document_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='鏂囨。鍒囩墖';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `policy_chunk`
--

LOCK TABLES `policy_chunk` WRITE;
/*!40000 ALTER TABLE `policy_chunk` DISABLE KEYS */;
/*!40000 ALTER TABLE `policy_chunk` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `policy_document`
--

DROP TABLE IF EXISTS `policy_document`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `policy_document` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `doc_title` varchar(100) COLLATE utf8mb4_general_ci NOT NULL,
  `doc_type` tinyint NOT NULL DEFAULT '1' COMMENT '1绁ㄥ姟鏀跨瓥 2閫?敼瑙勫垯 3甯歌?闂??',
  `related_product_id` bigint DEFAULT NULL COMMENT '鍙?叧鑱旂壒瀹氫骇鍝',
  `file_name` varchar(200) COLLATE utf8mb4_general_ci NOT NULL COMMENT '鍘熷?鏂囦欢鍚',
  `file_path` varchar(300) COLLATE utf8mb4_general_ci NOT NULL COMMENT '瀛樺偍璺?緞 uploads/policy/',
  `file_size` int DEFAULT NULL COMMENT '瀛楄妭',
  `chunk_count` int NOT NULL DEFAULT '0',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0寰呰В鏋?1宸茬敓鏁?2瑙ｆ瀽澶辫触 3宸插仠鐢',
  `fail_reason` varchar(300) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_type_status` (`doc_type`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='鏀跨瓥鏂囨。';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `policy_document`
--

LOCK TABLES `policy_document` WRITE;
/*!40000 ALTER TABLE `policy_document` DISABLE KEYS */;
/*!40000 ALTER TABLE `policy_document` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `product_channel_price`
--

DROP TABLE IF EXISTS `product_channel_price`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `product_channel_price` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `product_id` bigint NOT NULL,
  `channel_id` bigint NOT NULL,
  `price` decimal(12,2) NOT NULL COMMENT '鍒嗛攢浠?<=绁ㄩ潰浠? 涓氬姟灞傛牎楠?',
  `start_date` date NOT NULL COMMENT '鐢熸晥寮??',
  `end_date` date NOT NULL COMMENT '鐢熸晥缁撴潫',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1鐢熸晥 0鍋滅敤',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pc_start` (`product_id`,`channel_id`,`start_date`),
  KEY `idx_channel` (`channel_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='娓犻亾鍒嗛攢浠';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `product_channel_price`
--

LOCK TABLES `product_channel_price` WRITE;
/*!40000 ALTER TABLE `product_channel_price` DISABLE KEYS */;
/*!40000 ALTER TABLE `product_channel_price` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `scenic_spot`
--

DROP TABLE IF EXISTS `scenic_spot`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `scenic_spot` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `spot_name` varchar(100) COLLATE utf8mb4_general_ci NOT NULL COMMENT '鏅?尯鍚嶇О',
  `province` varchar(50) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `city` varchar(50) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `address` varchar(200) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `description` text COLLATE utf8mb4_general_ci COMMENT '绠?粙',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1涓婃灦 0涓嬫灦',
  `deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_spot_name` (`spot_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='鏅?尯';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `scenic_spot`
--

LOCK TABLES `scenic_spot` WRITE;
/*!40000 ALTER TABLE `scenic_spot` DISABLE KEYS */;
/*!40000 ALTER TABLE `scenic_spot` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `settlement_bill`
--

DROP TABLE IF EXISTS `settlement_bill`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `settlement_bill` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `bill_no` varchar(32) COLLATE utf8mb4_general_ci NOT NULL COMMENT 'STL+yyyyMMdd+娓犻亾id+搴忓彿',
  `channel_id` bigint NOT NULL,
  `period_start` date NOT NULL COMMENT '璐︽湡寮??',
  `period_end` date NOT NULL COMMENT '璐︽湡缁撴潫',
  `sales_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '搴旂粨閿?敭棰',
  `refund_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '閫??鍐插噺',
  `adjust_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '璋冩暣椤',
  `payable_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '搴旂粨=閿?敭-閫??+璋冩暣',
  `paid_amount` decimal(12,2) NOT NULL DEFAULT '0.00' COMMENT '绱??鍥炴?',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0寰呯‘璁?1娓犻亾宸茬‘璁?2閮ㄥ垎鍥炴? 3宸茬粨娓',
  `confirm_time` datetime DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bill_no` (`bill_no`),
  UNIQUE KEY `uk_channel_period` (`channel_id`,`period_start`,`period_end`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='缁撶畻鍗';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `settlement_bill`
--

LOCK TABLES `settlement_bill` WRITE;
/*!40000 ALTER TABLE `settlement_bill` DISABLE KEYS */;
/*!40000 ALTER TABLE `settlement_bill` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `settlement_detail`
--

DROP TABLE IF EXISTS `settlement_detail`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `settlement_detail` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `bill_id` bigint NOT NULL,
  `detail_type` tinyint NOT NULL COMMENT '1閿?敭 2閫?? 3璋冩暣',
  `order_id` bigint DEFAULT NULL COMMENT '閿?敭/閫??鍏宠仈璁㈠崟',
  `amount` decimal(12,2) NOT NULL,
  `diff_flag` tinyint NOT NULL DEFAULT '0' COMMENT '瀵硅处宸?紓鏍囪?',
  `diff_reason` varchar(200) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `remark` varchar(200) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_bill` (`bill_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='缁撶畻鏄庣粏';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `settlement_detail`
--

LOCK TABLES `settlement_detail` WRITE;
/*!40000 ALTER TABLE `settlement_detail` DISABLE KEYS */;
/*!40000 ALTER TABLE `settlement_detail` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `stock_sync_log`
--

DROP TABLE IF EXISTS `stock_sync_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `stock_sync_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `product_id` bigint NOT NULL,
  `travel_date` date NOT NULL,
  `change_type` tinyint NOT NULL COMMENT '1涓嬪崟閿佸畾 2鏀?粯鎵ｅ噺 3鍙栨秷閲婃斁 4閫??閲婃斁 5鎵嬪姩璋冩暣 6璁″垝鐢熸垚',
  `change_qty` int NOT NULL COMMENT '鍙樻洿鏁伴噺(甯︽柟鍚?',
  `before_qty` int NOT NULL COMMENT '鍙樻洿鍓嶅彲鍞',
  `after_qty` int NOT NULL COMMENT '鍙樻洿鍚庡彲鍞',
  `biz_no` varchar(50) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '鍏宠仈鍗曞彿(璁㈠崟鍙?鎵嬪伐)',
  `operator_id` bigint DEFAULT NULL COMMENT '鎿嶄綔浜',
  `remark` varchar(200) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_pt` (`product_id`,`travel_date`),
  KEY `idx_biz` (`biz_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='搴撳瓨鍙樻洿娴佹按';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `stock_sync_log`
--

LOCK TABLES `stock_sync_log` WRITE;
/*!40000 ALTER TABLE `stock_sync_log` DISABLE KEYS */;
/*!40000 ALTER TABLE `stock_sync_log` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_config`
--

DROP TABLE IF EXISTS `sys_config`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_config` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `config_key` varchar(100) COLLATE utf8mb4_general_ci NOT NULL COMMENT '閰嶇疆閿',
  `config_value` varchar(500) COLLATE utf8mb4_general_ci NOT NULL COMMENT '閰嶇疆鍊',
  `remark` varchar(200) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '璇存槑',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_config_key` (`config_key`)
) ENGINE=InnoDB AUTO_INCREMENT=25 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='绯荤粺閰嶇疆';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_config`
--

LOCK TABLES `sys_config` WRITE;
/*!40000 ALTER TABLE `sys_config` DISABLE KEYS */;
INSERT INTO `sys_config` VALUES (1,'order.pay_timeout_minutes','30','待支付订单超时分钟数','2026-09-01 21:06:11'),(2,'stock.plan_days','90','库存计划默认生成天数','2026-09-01 21:06:11'),(3,'ai.rag.top_k','4','RAG 检索条数','2026-09-01 21:06:11'),(4,'ai.rag.score_threshold','0.4','RAG 相似度阈值','2026-09-01 21:06:11'),(5,'ai.llm.model','qwen2.5:7b-instruct','Ollama 模型名','2026-09-01 21:06:11'),(6,'ai.embed.model','nomic-embed-text','Embedding 模型名','2026-09-01 21:06:11'),(7,'ai.nlquery.sql_timeout_ms','5000','NL2SQL 执行超时','2026-09-01 21:06:11'),(8,'ai.nlquery.max_rows','200','NL2SQL 最大返回行','2026-09-01 21:06:11');
/*!40000 ALTER TABLE `sys_config` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_job_log`
--

DROP TABLE IF EXISTS `sys_job_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_job_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `job_name` varchar(50) COLLATE utf8mb4_general_ci NOT NULL COMMENT 'settleBill/stockSnapshot/orderTimeout',
  `biz_date` date NOT NULL,
  `status` tinyint NOT NULL COMMENT '1鎴愬姛 2澶辫触 3鏈夊樊寮',
  `detail` varchar(500) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `cost_ms` int DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_job_date` (`job_name`,`biz_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='瀹氭椂浠诲姟鏃ュ織';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_job_log`
--

LOCK TABLES `sys_job_log` WRITE;
/*!40000 ALTER TABLE `sys_job_log` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_job_log` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_login_log`
--

DROP TABLE IF EXISTS `sys_login_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_login_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `username` varchar(50) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `login_type` tinyint NOT NULL COMMENT '1鐧诲綍 2鐧诲嚭',
  `success` tinyint NOT NULL,
  `ip` varchar(50) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `msg` varchar(200) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_username_time` (`username`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='鐧诲綍鏃ュ織';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_login_log`
--

LOCK TABLES `sys_login_log` WRITE;
/*!40000 ALTER TABLE `sys_login_log` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_login_log` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_operation_log`
--

DROP TABLE IF EXISTS `sys_operation_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_operation_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `user_id` bigint DEFAULT NULL,
  `username` varchar(50) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `module` varchar(50) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `operation` varchar(100) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `method` varchar(200) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '绫诲悕.鏂规硶',
  `params` text COLLATE utf8mb4_general_ci COMMENT '鑴辨晱鍚庡叆鍙',
  `result_code` tinyint DEFAULT NULL,
  `ip` varchar(50) COLLATE utf8mb4_general_ci DEFAULT NULL,
  `cost_ms` int DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_user_time` (`user_id`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='鎿嶄綔鏃ュ織';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_operation_log`
--

LOCK TABLES `sys_operation_log` WRITE;
/*!40000 ALTER TABLE `sys_operation_log` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_operation_log` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_role`
--

DROP TABLE IF EXISTS `sys_role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_role` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `role_code` varchar(32) COLLATE utf8mb4_general_ci NOT NULL COMMENT '瑙掕壊缂栫爜 ADMIN/OPERATOR/CHANNEL',
  `role_name` varchar(50) COLLATE utf8mb4_general_ci NOT NULL COMMENT '瑙掕壊鍚嶇О',
  `remark` varchar(200) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '澶囨敞',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_code` (`role_code`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='瑙掕壊琛';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_role`
--

LOCK TABLES `sys_role` WRITE;
/*!40000 ALTER TABLE `sys_role` DISABLE KEYS */;
INSERT INTO `sys_role` VALUES (1,'ADMIN','系统管理员','平台运维者','2026-09-01 21:06:11'),(2,'OPERATOR','景区运营人员','平台业务方','2026-09-01 21:06:11'),(3,'CHANNEL','渠道商用户','分销方','2026-09-01 21:06:11');
/*!40000 ALTER TABLE `sys_role` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_user`
--

DROP TABLE IF EXISTS `sys_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `username` varchar(50) COLLATE utf8mb4_general_ci NOT NULL COMMENT '鐧诲綍鍚',
  `password` varchar(100) COLLATE utf8mb4_general_ci NOT NULL COMMENT 'BCrypt瀵嗘枃',
  `real_name` varchar(50) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '濮撳悕',
  `phone` varchar(20) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '鎵嬫満鍙',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1鍚?敤 0绂佺敤',
  `channel_id` bigint DEFAULT NULL COMMENT '娓犻亾鍟嗙敤鎴锋墍灞炴笭閬? 骞冲彴鐢ㄦ埛涓篘ULL',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '閫昏緫鍒犻櫎',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='绯荤粺鐢ㄦ埛';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_user`
--

LOCK TABLES `sys_user` WRITE;
/*!40000 ALTER TABLE `sys_user` DISABLE KEYS */;
INSERT INTO `sys_user` VALUES (1,'admin','$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDa','系统管理员',NULL,1,NULL,0,'2026-09-01 21:06:11','2026-09-01 21:06:11'),(2,'operator','$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVEFDa','景区运营',NULL,1,NULL,0,'2026-09-01 21:06:11','2026-09-01 21:06:11');
/*!40000 ALTER TABLE `sys_user` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_user_role`
--

DROP TABLE IF EXISTS `sys_user_role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user_role` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `user_id` bigint NOT NULL,
  `role_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_role` (`user_id`,`role_id`),
  KEY `idx_role` (`role_id`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='鐢ㄦ埛瑙掕壊鍏崇郴';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_user_role`
--

LOCK TABLES `sys_user_role` WRITE;
/*!40000 ALTER TABLE `sys_user_role` DISABLE KEYS */;
INSERT INTO `sys_user_role` VALUES (1,1,1),(2,2,2);
/*!40000 ALTER TABLE `sys_user_role` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `ticket_code`
--

DROP TABLE IF EXISTS `ticket_code`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ticket_code` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `ticket_code` varchar(32) COLLATE utf8mb4_general_ci NOT NULL COMMENT '22浣嶇エ鐮?鍚獿uhn鏍￠獙浣?',
  `order_id` bigint NOT NULL,
  `order_item_id` bigint NOT NULL,
  `channel_id` bigint NOT NULL COMMENT '鍐椾綑鍔犻?娓犻亾鏌ヨ?',
  `product_id` bigint NOT NULL COMMENT '鍐椾綑鑷?槑缁',
  `travel_date` date NOT NULL COMMENT '鍐椾綑鑷?槑缁?鏍搁攢鏍￠獙鐢',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0鏈?娇鐢?1宸叉牳閿?2宸蹭綔搴',
  `verify_time` datetime DEFAULT NULL,
  `verify_user_id` bigint DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`ticket_code`),
  KEY `idx_order_item` (`order_item_id`),
  KEY `idx_travel_status` (`travel_date`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='绁ㄧ爜';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `ticket_code`
--

LOCK TABLES `ticket_code` WRITE;
/*!40000 ALTER TABLE `ticket_code` DISABLE KEYS */;
/*!40000 ALTER TABLE `ticket_code` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `ticket_product`
--

DROP TABLE IF EXISTS `ticket_product`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ticket_product` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `spot_id` bigint NOT NULL COMMENT '鎵?睘鏅?尯(閫昏緫澶栭敭)',
  `product_name` varchar(100) COLLATE utf8mb4_general_ci NOT NULL COMMENT '浜у搧鍚',
  `product_type` tinyint NOT NULL DEFAULT '1' COMMENT '1鎴愪汉绁?2鍎跨?绁?3浼樻儬绁?4鑱旂エ',
  `face_price` decimal(12,2) NOT NULL COMMENT '绁ㄩ潰浠',
  `valid_days` int NOT NULL DEFAULT '1' COMMENT '娓哥帺鏃ユ湡璧锋湁鏁堟湡澶╂暟',
  `refund_policy_text` text COLLATE utf8mb4_general_ci COMMENT '閫?敼瑙勫垯鎽樿?(涓庣煡璇嗗簱涓?嚧)',
  `description` text COLLATE utf8mb4_general_ci COMMENT '浜у搧绠?粙',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '0涓嬫灦 1涓婃灦',
  `deleted` tinyint NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_spot` (`spot_id`),
  KEY `idx_status_type` (`status`,`product_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='闂ㄧエ浜у搧';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `ticket_product`
--

LOCK TABLES `ticket_product` WRITE;
/*!40000 ALTER TABLE `ticket_product` DISABLE KEYS */;
/*!40000 ALTER TABLE `ticket_product` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `ticket_stock`
--

DROP TABLE IF EXISTS `ticket_stock`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ticket_stock` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭',
  `product_id` bigint NOT NULL,
  `travel_date` date NOT NULL COMMENT '娓哥帺鏃ユ湡',
  `total_qty` int NOT NULL DEFAULT '0' COMMENT '璁″垝鎬婚噺',
  `locked_qty` int NOT NULL DEFAULT '0' COMMENT '閿佸畾(寰呮敮浠樺崰鐢?',
  `sold_qty` int NOT NULL DEFAULT '0' COMMENT '宸插敭(宸叉敮浠?',
  `version` int NOT NULL DEFAULT '0' COMMENT '涔愯?閿佺増鏈?彿',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_product_date` (`product_id`,`travel_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='鏃ュ巻搴撳瓨';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `ticket_stock`
--

LOCK TABLES `ticket_stock` WRITE;
/*!40000 ALTER TABLE `ticket_stock` DISABLE KEYS */;
/*!40000 ALTER TABLE `ticket_stock` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping routines for database 'ticket_distribution'
--
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-09-01 22:13:48
