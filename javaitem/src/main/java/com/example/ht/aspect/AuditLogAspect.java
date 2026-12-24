package com.example.ht.aspect;

import com.example.ht.annotation.AuditLog;
import com.example.ht.service.AuditLogService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;

/**
 * 审计日志AOP拦截器
 * 
 * @author ht
 * @since 2024-01-01
 */
@Aspect
@Component
@Slf4j
public class AuditLogAspect {

    @Autowired
    private AuditLogService auditLogService;

    @Autowired
    private ObjectMapper objectMapper;

    @Around("@annotation(com.example.ht.annotation.AuditLog)")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        long startTime = System.currentTimeMillis();
        
        // 获取注解信息
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        AuditLog auditLogAnnotation = method.getAnnotation(AuditLog.class);
        
        // 获取请求信息
        String requestIp = "";
        String userAgent = "";
        try {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                requestIp = getClientIp(request);
                userAgent = request.getHeader("User-Agent");
            }
        } catch (Exception e) {
            log.warn("获取请求信息失败", e);
        }
        
        // 获取方法参数
        String params = "";
        if (auditLogAnnotation.logParams()) {
            try {
                Object[] args = joinPoint.getArgs();
                if (args != null && args.length > 0) {
                    params = objectMapper.writeValueAsString(args);
                }
            } catch (JsonProcessingException e) {
                log.warn("序列化方法参数失败", e);
                params = "序列化失败";
            }
        }
        
        Object result = null;
        String resultStr = "";
        String failureReason = "";
        boolean success = true;
        
        try {
            // 执行目标方法
            result = joinPoint.proceed();
            
            // 记录返回结果
            if (auditLogAnnotation.logResult() && result != null) {
                try {
                    resultStr = objectMapper.writeValueAsString(result);
                } catch (JsonProcessingException e) {
                    log.warn("序列化返回结果失败", e);
                    resultStr = "序列化失败";
                }
            }
            
        } catch (Exception e) {
            success = false;
            failureReason = e.getMessage();
            throw e;
        } finally {
            long executionTime = System.currentTimeMillis() - startTime;
            
            // 异步记录日志
            recordAuditLogAsync(auditLogAnnotation, params, resultStr, success, failureReason, 
                               executionTime, requestIp, userAgent);
        }
        
        return result;
    }
    
    /**
     * 异步记录审计日志
     */
    private void recordAuditLogAsync(AuditLog auditLogAnnotation, String params, String result, 
                                   boolean success, String failureReason, long executionTime,
                                   String requestIp, String userAgent) {
        try {
            // 这里可以使用线程池异步执行，避免影响主业务流程
            // 简化版本直接同步调用
            auditLogService.recordLog(
                auditLogAnnotation.operationType(),
                auditLogAnnotation.operationModule(),
                getCurrentUserId(), // 需要实现获取当前用户ID的方法
                getCurrentUserName(), // 需要实现获取当前用户名的方法
                getCurrentUserType(), // 需要实现获取当前用户类型的方法
                null, // 资源ID需要从方法参数中提取
                null, // 资源类型需要从方法参数中提取
                auditLogAnnotation.description(),
                params,
                success ? result : null,
                requestIp,
                userAgent
            );
        } catch (Exception e) {
            log.error("记录审计日志失败", e);
        }
    }
    
    /**
     * 获取客户端真实IP
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        return ip;
    }
    
    /**
     * 获取当前用户ID
     * 需要根据实际的用户认证机制实现
     */
    private Long getCurrentUserId() {
        // TODO: 从SecurityContext或Session中获取当前用户ID
        return 1L; // 临时返回固定值
    }
    
    /**
     * 获取当前用户名
     * 需要根据实际的用户认证机制实现
     */
    private String getCurrentUserName() {
        // TODO: 从SecurityContext或Session中获取当前用户名
        return "admin"; // 临时返回固定值
    }
    
    /**
     * 获取当前用户类型
     * 需要根据实际的用户认证机制实现
     */
    private String getCurrentUserType() {
        // TODO: 从SecurityContext或Session中获取当前用户类型
        return "ADMIN"; // 临时返回固定值
    }
}