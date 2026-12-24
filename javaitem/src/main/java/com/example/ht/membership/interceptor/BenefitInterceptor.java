package com.example.ht.membership.interceptor;

import com.example.ht.membership.dto.BenefitDetailVO;
import com.example.ht.membership.dto.BenefitRequiredVO;
import com.example.ht.membership.service.BenefitCheckService;
import com.example.ht.security.SecurityUserUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * 权益拦截器
 * 用于校验用户是否拥有访问特定API的权益
 * 
 * 校验逻辑：
 * 1. 如果API不需要权益保护，请求通过
 * 2. 如果用户未登录，返回401
 * 3. 如果用户已登录但无对应权益，返回403
 * 4. 如果用户拥有对应权益，请求通过
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BenefitInterceptor implements HandlerInterceptor {

    private final BenefitCheckService benefitCheckService;
    private final ObjectMapper objectMapper;

    /**
     * 请求预处理
     * 在Controller方法执行前进行权益校验
     *
     * @param request HTTP请求
     * @param response HTTP响应
     * @param handler 处理器
     * @return 是否继续执行
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String requestPath = request.getRequestURI();
        log.debug("权益拦截器处理请求: {}", requestPath);

        // 1. 查找该API需要的权益
        Long requiredBenefitId = benefitCheckService.findRequiredBenefitByApiPath(requestPath);
        if (requiredBenefitId == null) {
            // 该API不需要权益保护，直接通过
            log.debug("API {} 不需要权益保护", requestPath);
            return true;
        }

        log.debug("API {} 需要权益ID: {}", requestPath, requiredBenefitId);

        // 2. 获取当前用户
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            // 用户未登录，返回401
            log.warn("用户未登录，拒绝访问受保护API: {}", requestPath);
            writeUnauthorizedError(response);
            return false;
        }

        // 3. 检查用户是否拥有该权益
        boolean hasBenefit = benefitCheckService.hasUserBenefit(userId, requiredBenefitId);
        if (!hasBenefit) {
            // 用户无对应权益，返回403
            log.warn("用户 {} 无权益 {} 访问API: {}", userId, requiredBenefitId, requestPath);
            writeBenefitRequiredError(response, requiredBenefitId);
            return false;
        }

        // 4. 用户拥有权益，允许访问
        log.debug("用户 {} 拥有权益 {}，允许访问API: {}", userId, requiredBenefitId, requestPath);
        return true;
    }


    /**
     * 写入401未授权错误响应
     *
     * @param response HTTP响应
     * @author BlackJack
     * @date 2026-01-12
     */
    private void writeUnauthorizedError(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");

        Map<String, Object> result = new HashMap<>();
        result.put("code", 401);
        result.put("message", "未登录");
        result.put("data", null);

        response.getWriter().write(objectMapper.writeValueAsString(result));
    }

    /**
     * 写入403权益不足错误响应
     * 包含所需权益信息和可购买的套餐列表
     *
     * @param response HTTP响应
     * @param requiredBenefitId 所需权益ID
     * @author BlackJack
     * @date 2026-01-12
     */
    private void writeBenefitRequiredError(HttpServletResponse response, Long requiredBenefitId) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json;charset=UTF-8");

        // 获取权益详情
        BenefitDetailVO benefitDetail = benefitCheckService.getBenefitDetail(requiredBenefitId);

        // 构建响应数据
        BenefitRequiredVO benefitRequired = new BenefitRequiredVO();
        if (benefitDetail != null) {
            benefitRequired.setRequiredBenefitId(benefitDetail.getBenefitId());
            benefitRequired.setRequiredBenefitName(benefitDetail.getBenefitName());
            benefitRequired.setRequiredBenefitDesc(benefitDetail.getBenefitDesc());
            benefitRequired.setRequiredBenefitIcon(benefitDetail.getBenefitIcon());
            benefitRequired.setAvailablePackages(benefitDetail.getAvailablePackages());
        } else {
            benefitRequired.setRequiredBenefitId(requiredBenefitId);
            benefitRequired.setRequiredBenefitName("未知权益");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("code", 403);
        result.put("message", "权益不足");
        result.put("data", benefitRequired);

        response.getWriter().write(objectMapper.writeValueAsString(result));
    }
}
