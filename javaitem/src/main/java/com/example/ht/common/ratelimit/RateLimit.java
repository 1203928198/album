package com.example.ht.common.ratelimit;

import java.lang.annotation.*;

/**
 * 最小可插拔-接口限流注解（默认通过配置关闭对应切面）
 */
@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimit {
    /** 每秒允许的请求数（QPS） */
    double permitsPerSecond() default 5.0;

    /** 允许的突发容量（令牌桶容量） */
    int burst() default 10;

    /** 自定义键（可选），为空则按方法+用户生成 */
    String key() default "";
}

