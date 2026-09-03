package com.huangxin.tds.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 报表聚合查询(规格书 4.4 / 6.3.7).
 *
 * <p>口径统一在此定义(与 AI 分析共用, 保证一致):
 * <ul>
 *   <li>销售额/订单数: distribution_order 中 status &gt;= 1(已支付及之后)的订单, 按 pay_time 归集</li>
 *   <li>退款额: status=6 的 refund_amount</li>
 *   <li>票量: order_item.quantity 汇总</li>
 *   <li>核销率: 已核销 / (已核销 + 未使用), 作废票码不计入分母</li>
 * </ul>
 *
 * <p>说明: 自定义 SQL 不会触发 MyBatis-Plus 的 @TableLogic, 故每条语句都显式带上 deleted = 0。
 * 粒度用 CASE + 绑定参数实现(而非 ${} 拼接), 避免 SQL 注入。
 */
@Mapper
public interface ReportMapper {

    /** 销售趋势: 按 pay_time 归集, 粒度 day/week/month */
    @Select("""
            SELECT
              CASE #{granularity}
                WHEN 'week'  THEN DATE_FORMAT(DATE_SUB(DATE(o.pay_time), INTERVAL WEEKDAY(DATE(o.pay_time)) DAY), '%Y-%m-%d')
                WHEN 'month' THEN DATE_FORMAT(o.pay_time, '%Y-%m-01')
                ELSE DATE_FORMAT(o.pay_time, '%Y-%m-%d')
              END AS period,
              COUNT(*) AS orders,
              COALESCE(SUM(o.total_amount), 0) AS amount,
              COALESCE(SUM((SELECT SUM(oi.quantity) FROM order_item oi WHERE oi.order_id = o.id)), 0) AS qty
            FROM distribution_order o
            WHERE o.deleted = 0
              AND o.status >= 1
              AND o.pay_time >= #{from}
              AND o.pay_time <  #{to}
              AND (#{channelId} IS NULL OR o.channel_id = #{channelId})
              AND (#{productId} IS NULL OR EXISTS (SELECT 1 FROM order_item oi2
                    WHERE oi2.order_id = o.id AND oi2.product_id = #{productId}))
            GROUP BY period
            ORDER BY period
            """)
    List<Map<String, Object>> salesTrend(@Param("granularity") String granularity,
                                         @Param("from") LocalDateTime from,
                                         @Param("to") LocalDateTime to,
                                         @Param("channelId") Long channelId,
                                         @Param("productId") Long productId);

    /** 产品排行: 按 order_item 聚合, 销售额降序取前 top */
    @Select("""
            SELECT oi.product_id AS productId,
                   MAX(oi.product_name) AS productName,
                   COUNT(DISTINCT oi.order_id) AS orders,
                   COALESCE(SUM(oi.quantity), 0) AS qty,
                   COALESCE(SUM(oi.subtotal), 0) AS amount
            FROM order_item oi
            JOIN distribution_order o ON o.id = oi.order_id
            WHERE o.deleted = 0
              AND o.status >= 1
              AND o.pay_time >= #{from}
              AND o.pay_time <  #{to}
              AND (#{channelId} IS NULL OR o.channel_id = #{channelId})
            GROUP BY oi.product_id
            ORDER BY amount DESC
            LIMIT #{top}
            """)
    List<Map<String, Object>> productRank(@Param("from") LocalDateTime from,
                                          @Param("to") LocalDateTime to,
                                          @Param("channelId") Long channelId,
                                          @Param("top") int top);

    /** 渠道占比: 按 channel_id 聚合销售额 */
    @Select("""
            SELECT o.channel_id AS channelId,
                   COALESCE(MAX(c.channel_name), CONCAT('渠道#', o.channel_id)) AS channelName,
                   COUNT(*) AS orders,
                   COALESCE(SUM(o.total_amount), 0) AS amount
            FROM distribution_order o
            LEFT JOIN channel c ON c.id = o.channel_id AND c.deleted = 0
            WHERE o.deleted = 0
              AND o.status >= 1
              AND o.pay_time >= #{from}
              AND o.pay_time <  #{to}
            GROUP BY o.channel_id
            ORDER BY amount DESC
            """)
    List<Map<String, Object>> channelShare(@Param("from") LocalDateTime from,
                                           @Param("to") LocalDateTime to);

    /** 核销率: 按票码 travel_date(游玩日期)归集 */
    @Select("""
            SELECT DATE_FORMAT(t.travel_date, '%Y-%m-%d') AS period,
                   COUNT(*) AS total,
                   COALESCE(SUM(t.status = 1), 0) AS verified,
                   COALESCE(SUM(t.status = 0), 0) AS unused,
                   COALESCE(SUM(t.status = 2), 0) AS voided
            FROM ticket_code t
            JOIN distribution_order o ON o.id = t.order_id
            WHERE o.deleted = 0
              AND o.status >= 1
              AND t.travel_date >= #{from}
              AND t.travel_date <  #{to}
              AND (#{channelId} IS NULL OR t.channel_id = #{channelId})
            GROUP BY period
            ORDER BY period
            """)
    List<Map<String, Object>> verifyRate(@Param("from") LocalDate from,
                                         @Param("to") LocalDate to,
                                         @Param("channelId") Long channelId);

    /** 区间销售额(含退款额与订单数) */
    @Select("""
            SELECT COUNT(*) AS orders,
                   COALESCE(SUM(o.total_amount), 0) AS amount,
                   COALESCE(SUM(o.refund_amount), 0) AS refund
            FROM distribution_order o
            WHERE o.deleted = 0
              AND o.status >= 1
              AND o.pay_time >= #{from}
              AND o.pay_time <  #{to}
              AND (#{channelId} IS NULL OR o.channel_id = #{channelId})
            """)
    Map<String, Object> summary(@Param("from") LocalDateTime from,
                                @Param("to") LocalDateTime to,
                                @Param("channelId") Long channelId);

    /** 全局核销概况(看板核销率用): 已核销 / (已核销 + 未使用) */
    @Select("""
            SELECT COALESCE(SUM(t.status = 1), 0) AS verified,
                   COALESCE(SUM(t.status = 0), 0) AS unused,
                   COALESCE(SUM(t.status = 2), 0) AS voided
            FROM ticket_code t
            JOIN distribution_order o ON o.id = t.order_id
            WHERE o.deleted = 0
              AND o.status >= 1
              AND (#{channelId} IS NULL OR t.channel_id = #{channelId})
            """)
    Map<String, Object> verifySummary(@Param("channelId") Long channelId);

    /** 待审核渠道数(channel.status = 0) */
    @Select("SELECT COUNT(*) FROM channel WHERE deleted = 0 AND status = 0")
    long pendingAuditChannel();

    /** 退款待审数(order.status = 5) */
    @Select("""
            SELECT COUNT(*) FROM distribution_order
            WHERE deleted = 0 AND status = 5
              AND (#{channelId} IS NULL OR channel_id = #{channelId})
            """)
    long pendingRefund(@Param("channelId") Long channelId);

    /** 待确认结算单数(settlement_bill.status = 0) */
    @Select("""
            SELECT COUNT(*) FROM settlement_bill
            WHERE status = 0
              AND (#{channelId} IS NULL OR channel_id = #{channelId})
            """)
    long pendingSettleConfirm(@Param("channelId") Long channelId);

    /** 销售明细(CSV 导出用): 平铺订单 + 明细 */
    @Select("""
            SELECT o.order_no AS orderNo,
                   DATE_FORMAT(o.pay_time, '%Y-%m-%d %H:%i:%s') AS payTime,
                   COALESCE(c.channel_name, CONCAT('渠道#', o.channel_id)) AS channelName,
                   COALESCE(MAX(oi.product_name), '-') AS productName,
                   COALESCE(MAX(oi.travel_date), '') AS travelDate,
                   MAX(oi.quantity) AS qty,
                   o.total_amount AS amount,
                   o.refund_amount AS refund,
                   CASE o.status WHEN 1 THEN '已出票' WHEN 2 THEN '部分核销' WHEN 3 THEN '已完成'
                                 WHEN 5 THEN '退款中' WHEN 6 THEN '已退款' ELSE o.status END AS statusText
            FROM distribution_order o
            LEFT JOIN order_item oi ON oi.order_id = o.id
            LEFT JOIN channel c ON c.id = o.channel_id AND c.deleted = 0
            WHERE o.deleted = 0
              AND o.status >= 1
              AND o.pay_time >= #{from}
              AND o.pay_time <  #{to}
              AND (#{channelId} IS NULL OR o.channel_id = #{channelId})
              AND (#{productId} IS NULL OR oi.product_id = #{productId})
            GROUP BY o.id
            ORDER BY o.pay_time DESC
            LIMIT #{limit}
            """)
    List<Map<String, Object>> salesDetail(@Param("from") LocalDateTime from,
                                          @Param("to") LocalDateTime to,
                                          @Param("channelId") Long channelId,
                                          @Param("productId") Long productId,
                                          @Param("limit") int limit);

    /** 明细总条数(CSV 导出前先探量, 超限则截断) */
    @Select("""
            SELECT COUNT(*) FROM distribution_order o
            WHERE o.deleted = 0
              AND o.status >= 1
              AND o.pay_time >= #{from}
              AND o.pay_time <  #{to}
              AND (#{channelId} IS NULL OR o.channel_id = #{channelId})
              AND (#{productId} IS NULL OR EXISTS (SELECT 1 FROM order_item oi
                    WHERE oi.order_id = o.id AND oi.product_id = #{productId}))
            """)
    long salesDetailCount(@Param("from") LocalDateTime from,
                          @Param("to") LocalDateTime to,
                          @Param("channelId") Long channelId,
                          @Param("productId") Long productId);

    /** 单渠道区间销售额(渠道占比算分母用, 非必需但便于校验) */
    @Select("""
            SELECT COALESCE(SUM(total_amount), 0) FROM distribution_order
            WHERE deleted = 0 AND status >= 1
              AND pay_time >= #{from} AND pay_time < #{to}
              AND channel_id = #{channelId}
            """)
    BigDecimal channelAmount(@Param("from") LocalDateTime from,
                             @Param("to") LocalDateTime to,
                             @Param("channelId") Long channelId);
}
