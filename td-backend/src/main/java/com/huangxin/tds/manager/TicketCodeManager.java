package com.huangxin.tds.manager;

import org.springframework.stereotype.Component;

import java.util.Random;

/**
 * 票码生成器(规格书 5.3.11 / 4.3.3).
 * 规则: 22 位纯数字, 末位为 Luhn 校验位(算法 6.4.2).
 */
@Component
public class TicketCodeManager {

    private final Random r = new Random();

    /** 生成 22 位票码(21 位随机数字 + 1 位 Luhn 校验位) */
    public String generate() {
        StringBuilder sb = new StringBuilder(22);
        for (int i = 0; i < 21; i++) {
            sb.append(r.nextInt(10));
        }
        sb.append(luhnCheckDigit(sb.toString()));
        return sb.toString();
    }

    /** 对给定数字串计算 Luhn 校验位(0-9), 使整体满足 Luhn 校验 */
    private int luhnCheckDigit(String digits) {
        int sum = 0;
        boolean alternate = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (alternate) {
                d *= 2;
                if (d > 9) d -= 9;
            }
            sum += d;
            alternate = !alternate;
        }
        return (10 - (sum % 10)) % 10;
    }
}
