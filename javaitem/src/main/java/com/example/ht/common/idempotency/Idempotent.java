package com.example.ht.common.idempotency;

import java.lang.annotation.*;

/**
 * 最小可插拔-接口幂等注解（默认通过配置关闭对应切面）
 */
@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Idempotent {
    /**
     * 幂等窗口（秒），在窗口内相同请求视为重复提交
     */
    int windowSeconds() default 10;

    /**
     * 自定义键（可选），为空则自动根据方法+用户+参数生成
     */
    String key() default "";
}

