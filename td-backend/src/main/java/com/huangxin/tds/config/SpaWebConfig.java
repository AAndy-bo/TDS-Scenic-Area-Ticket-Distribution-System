package com.huangxin.tds.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * SPA history 模式兜底配置。
 *
 * <p>前端使用 {@code createWebHistory()} (history 模式), 刷新深链 / 直接访问子路由
 * (如 {@code /ai/chat}) 时浏览器会向服务端请求该路径, 需由服务端把未知的前端路由
 * 转发到 {@code /index.html}, 再由前端路由接管。</p>
 *
 * <p>设计要点 (已验证可行):
 * <ul>
 *   <li>用 view controller 匹配 <b>1 / 2 / 3 段</b> 路径, 每段都施加负向预查守卫
 *       {@code ^(?!api|swagger-ui|v3|actuator|error|.*\.).*$}, 全部 {@code forward:/index.html}。</li>
 *   <li>守卫排除保留前缀 ({@code api / swagger-ui / v3 / actuator / error}) 与
 *       <b>含点的段</b> (静态资源如 {@code /assets/index-abc.js} 的末段含 {@code .}),
 *       从而不会遮蔽 {@code /api/**}、静态资源、Swagger、Actuator、/error。</li>
 *   <li>根路径 {@code /} 由 Spring 默认 welcome page (static/index.html) 兜底, 不在此处映射。</li>
 * </ul>
 *
 * <p><b>不要</b>改用 catch-all {@code @RequestMapping("/**")} 控制器 —— 它会抢在静态资源
 * 处理器之前, 导致 JS / CSS 无法加载。view controller 的优先级低于静态资源处理器,
 * 含点的静态资源路径不会被命中, 因此静态资源正常返回。</p>
 */
@Configuration
public class SpaWebConfig implements WebMvcConfigurer {

    /**
     * 单个路径段的守卫正则: 排除保留前缀与含点的静态资源段。
     * Java 字符串里写成 {@code "^(?!api|swagger-ui|v3|actuator|error|.*\\.).*$"}。
     */
    private static final String SEGMENT_GUARD =
            "^(?!api|swagger-ui|v3|actuator|error|.*\\.).*$";

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // 1 段: /foo  -> 转发 index.html
        registry.addViewController("/{seg1:" + SEGMENT_GUARD + "}")
                .setViewName("forward:/index.html");

        // 2 段: /foo/bar  -> 转发 index.html (如 /ai/chat)
        registry.addViewController(
                        "/{seg1:" + SEGMENT_GUARD + "}/{seg2:" + SEGMENT_GUARD + "}")
                .setViewName("forward:/index.html");

        // 3 段: /foo/bar/baz  -> 转发 index.html
        registry.addViewController(
                        "/{seg1:" + SEGMENT_GUARD + "}/{seg2:" + SEGMENT_GUARD
                                + "}/{seg3:" + SEGMENT_GUARD + "}")
                .setViewName("forward:/index.html");
    }
}
