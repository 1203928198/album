package com.example.ht.onboard.controller;

import com.alibaba.fastjson.JSONObject;
import com.example.ht.common.Result;
import com.example.ht.onboard.security.MerchantOnboardCallbackSecurityService;
import com.example.ht.onboard.service.MerchantOnboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.Enumeration;

/**
 * 商户进件回调接口（无需鉴权）
 *
 * <p>注意：本 Controller 位于 {@code /callback/**}，在安全配置中为 permitAll，
 * 因此每个回调入口都必须先经过 {@link MerchantOnboardCallbackSecurityService} 的来源校验，
 * 校验失败直接返回失败且不得进入业务处理（先校验后处理）。</p>
 */
@RestController
@RequestMapping("/callback/merchant/onboard")
@RequiredArgsConstructor
@Tag(name = "MerchantOnboardCallback", description = "商户进件回调接口")
@Slf4j
public class MerchantOnboardCallbackController {

    private final MerchantOnboardService onboardService;
    private final MerchantOnboardCallbackSecurityService callbackSecurityService;

    /**
     * 从 HttpServletRequest 中提取参数转为 JSONObject
     * 支持 application/x-www-form-urlencoded 和 application/json
     */
    private JSONObject extractRequestParams(HttpServletRequest request) {
        JSONObject jsonObject = new JSONObject();
        Enumeration<String> paramNames = request.getParameterNames();
        while (paramNames.hasMoreElements()) {
            String paramName = paramNames.nextElement();
            String paramValue = request.getParameter(paramName);
            jsonObject.put(paramName, paramValue);
        }
        return jsonObject;
    }

    @PostMapping("/notify/basicdata")
    @Operation(summary = "进件审核回调", description = "汇付进件审核结果异步通知")
    public Result<String> notifyBasicdata(HttpServletRequest request) {
        // 从表单参数获取数据（汇付回调使用 application/x-www-form-urlencoded）
        JSONObject requestObj = extractRequestParams(request);
        log.info("收到进件审核回调：{}", requestObj);
        if (requestObj == null || requestObj.isEmpty()) return Result.error("请求参数不能为空");
        if (!callbackSecurityService.verifyCallback(request, requestObj, "notify/basicdata")) {
            return Result.error("回调校验失败");
        }
        return onboardService.handleBasicdataNotify(requestObj);
    }

    @PostMapping("/notify/busiAudit")
    @Operation(summary = "业务开通审核回调", description = "汇付业务开通申请单审核结果异步通知")
    public Result<String> notifyBusiAudit(HttpServletRequest request) {
        // 从表单参数获取数据（汇付回调使用 application/x-www-form-urlencoded）
        JSONObject requestObj = extractRequestParams(request);
        log.info("收到业务开通审核回调：{}", requestObj);
        if (requestObj == null || requestObj.isEmpty()) return Result.error("请求参数不能为空");
        if (!callbackSecurityService.verifyCallback(request, requestObj, "notify/busiAudit")) {
            return Result.error("回调校验失败");
        }
        return onboardService.handleBusiAuditNotify(requestObj);
    }

    @PostMapping("/notify/busiResult")
    @Operation(summary = "业务开通结果回调", description = "汇付各支付渠道开通结果异步通知")
    public Result<String> notifyBusiResult(HttpServletRequest request) {
        // 从表单参数获取数据（汇付回调使用 application/x-www-form-urlencoded）
        JSONObject requestObj = extractRequestParams(request);
        log.info("收到业务开通结果回调：{}", requestObj);
        if (requestObj == null || requestObj.isEmpty()) return Result.error("请求参数不能为空");
        if (!callbackSecurityService.verifyCallback(request, requestObj, "notify/busiResult")) {
            return Result.error("回调校验失败");
        }
        return onboardService.handleBusiResultNotify(requestObj);
    }

    @PostMapping("/notify/agreement")
    @Operation(summary = "电子协议签署回调", description = "汇付电子协议签署结果异步通知")
    public Result<String> notifyAgreement(HttpServletRequest request) {
        // 从表单参数获取数据（汇付回调使用 application/x-www-form-urlencoded）
        JSONObject requestObj = extractRequestParams(request);
        log.info("收到电子协议签署回调：{}", requestObj);
        if (requestObj == null || requestObj.isEmpty()) return Result.error("请求参数不能为空");
        if (!callbackSecurityService.verifyCallback(request, requestObj, "notify/agreement")) {
            return Result.error("回调校验失败");
        }
        return onboardService.handleAgreementNotify(requestObj);
    }

    @PostMapping("/notify/wxConfig")
    @Operation(summary = "微信商户配置回调", description = "汇付微信商户配置结果异步通知")
    public Result<String> notifyWxConfig(HttpServletRequest request) {
        // 从表单参数获取数据（汇付回调使用 application/x-www-form-urlencoded）
        JSONObject requestObj = extractRequestParams(request);
        log.info("收到微信商户配置回调：{}", requestObj);
        if (requestObj == null || requestObj.isEmpty()) return Result.error("请求参数不能为空");
        // 该回调可篡改商户微信绑定状态，历史实现无任何验签/来源校验，这里先校验后处理
        if (!callbackSecurityService.verifyCallback(request, requestObj, "notify/wxConfig")) {
            return Result.error("回调校验失败");
        }
        return onboardService.handleWxConfigNotify(requestObj);
    }
}
