package com.huangxin.tds;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * TDS 景区门票分销系统 - Java 主服务启动类
 *
 * @author huangxin 2026-09
 */
@SpringBootApplication
@EnableScheduling
public class TdsApplication {

    public static void main(String[] args) {
        SpringApplication.run(TdsApplication.class, args);
    }
}
