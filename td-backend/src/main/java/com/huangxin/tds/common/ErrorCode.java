package com.huangxin.tds.common;

import lombok.Getter;

/**
 * 错误码分段: 100x 认证 200x 渠道 300x 订单/库存 310x 核销 400x 结算 500x AI 9999 未知
 *
 * @author huangxin 2026-09
 */
@Getter
public enum ErrorCode {

    // 认证 100x
    PASSWORD_ERROR(1001, "用户名或密码错误"),
    ACCOUNT_LOCKED(1002, "连续登录失败次数过多, 账号已锁定, 请稍后再试"),
    ACCOUNT_DISABLED(1003, "账号已被禁用"),
    UNAUTHORIZED(1000, "未登录或登录已过期"),
    USERNAME_EXISTS(1005, "用户名已存在"),
    FORBIDDEN(1004, "无权访问该资源(越权)"),

    // 渠道 200x
    CHANNEL_NAME_EXISTS(2001, "渠道商名称已存在"),
    SPOT_HAS_ONSALE_PRODUCT(2002, "景区存在在售产品, 不可删除"),
    CHANNEL_FROZEN(2003, "渠道商已被冻结, 暂无法下单"),
    CHANNEL_AUDITED(2004, "渠道商已审核, 不可重复审核"),

    // 产品 300x
    PRODUCT_HAS_ORDER(3007, "产品已产生订单, 不可删除, 仅可下架"),

    // 订单/库存 300x
    STOCK_NOT_ENOUGH(3001, "库存不足"),
    PRODUCT_OFF_SHELF(3002, "产品已下架"),
    DATE_INVALID(3004, "游玩日期无效(需大于等于今天)"),
    ORDER_STATE_ERROR(3005, "订单状态不允许该操作"),
    REFUND_NOT_ALLOWED(3006, "已核销的票不可退款"),

    // 核销 310x
    TICKET_INVALID(3101, "票码无效"),
    TICKET_ALREADY_VERIFIED(3102, "该票已核销"),
    TICKET_NOT_IN_VALID_DATE(3103, "未到票码有效使用日期"),
    TICKET_VOIDED(3104, "该票已作废"),

    // 结算 400x
    SETTLE_STATE_ERROR(4001, "结算单状态不允许该操作"),
    SETTLE_OVERPAID(4002, "回款金额超过应结金额"),

    // AI 500x
    AI_SERVICE_UNAVAILABLE(5001, "AI 服务暂不可用, 请稍后再试"),
    AI_NOT_READY(5002, "AI 模型尚未就绪, 请稍后再试"),

    UNKNOWN(9999, "系统繁忙, 请稍后再试");

    private final int code;
    private final String msg;

    ErrorCode(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }
}
