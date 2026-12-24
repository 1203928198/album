package com.example.ht.security;

import com.example.ht.common.ErrorCode;
import com.example.ht.common.Result;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * JWT认证入口点
 * 处理未认证访问的统一响应
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Component
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                        AuthenticationException authException) throws IOException {
        
        log.warn("Unauthorized access attempt to: {} from IP: {}, reason: {}", 
                request.getRequestURI(), 
                getClientIpAddress(request), 
                authException.getMessage());
                
        response.setContentType("application/json;charset=UTF-8");
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        
        // 根据具体的认证异常类型返回更详细的错误信息
        ErrorCode errorCode = determineErrorCode(request, authException);
        Result<Object> result = Result.error(errorCode.code(), errorCode.msg());
        
        response.getWriter().write(objectMapper.writeValueAsString(result));
    }
    
    /**
     * 根据请求和异常确定具体的错误码
     */
    private ErrorCode determineErrorCode(HttpServletRequest request, AuthenticationException authException) {
        String authHeader = request.getHeader("Authorization");
        
        if (authHeader == null || authHeader.trim().isEmpty()) {
            return ErrorCode.TOKEN_MISSING;
        }
        
        if (!authHeader.startsWith("Bearer ")) {
            return ErrorCode.TOKEN_MALFORMED;
        }
        
        // 如果有Authorization header但认证失败，通常是token无效
        return ErrorCode.TOKEN_INVALID;
    }
    
    /**
     * 获取客户端真实IP地址
     */
    private String getClientIpAddress(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isEmpty() && !"unknown".equalsIgnoreCase(xff)) {
            return xff.split(",")[0].trim();
        }
        
        String xri = request.getHeader("X-Real-IP");
        if (xri != null && !xri.isEmpty() && !"unknown".equalsIgnoreCase(xri)) {
            return xri;
        }
        
        return request.getRemoteAddr();
    }
}
