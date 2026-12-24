package com.example.ht.annotation;

import java.lang.annotation.*;

/**
 * 审计日志注解
 * 用于标记需要记录操作日志的方法
 * 
 * @author ht
 * @since 2024-01-01
 */
@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface AuditLog {

    /**
     * 操作类型
     */
    String operationType();

    /**
     * 操作模块
     */
    String operationModule();

    /**
     * 操作描述
     */
    String description();

    /**
     * 是否记录请求参数
     */
    boolean logParams() default true;

    /**
     * 是否记录返回结果
     */
    boolean logResult() default true;

    /**
     * 是否敏感操作
     */
    boolean sensitive() default false;

    /**
     * 风险等级：LOW-低，MEDIUM-中，HIGH-高
     */
    String riskLevel() default "LOW";
}