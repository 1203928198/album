 package com.example.ht.payment.controller;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.payment.PaymentSuccessDispatcher;
import com.example.ht.entity.OrderInfo;
import com.example.ht.enums.OrderStatus;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.payment.config.PlatformPayConfig;
import com.example.ht.payment.config.PlatformPaymentConfigCache;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.enums.PaymentStatus;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.security.WechatCallbackValidator;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import com.github.binarywang.wxpay.bean.notify.WxPayNotifyResponse;
import com.github.binarywang.wxpay.bean.notify.WxPayOrderNotifyResult;
import com.github.binarywang.wxpay.config.WxPayConfig;
import com.github.binarywang.wxpay.exception.WxPayException;
import com.github.binarywang.wxpay.service.WxPayService;
import com.github.binarywang.wxpay.service.impl.WxPayServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.io.BufferedReader;
import java.io.IOException;
import java.time.LocalDateTime;

/**
 * 平台支付回调Controller
 * 接收平台收款的微信支付回调（会员购买、代理商购买等）
 *
 * @author BlackJack
 * @date 2026-01-14
 * @update BlackJack 2026-01-15 修复路径映射，去掉/api前缀（context-path已包含）
 */
@Slf4j
@RestController
@RequestMapping("/platform-pay")
@RequiredArgsConstructor
public class PlatformPayCallbackController {

    private final PlatformPaymentConfigCache configCache;
    private final PaymentSuccessDispatcher paymentSuccessDispatcher;
    private final PaymentOrderMapper paymentOrderMapper;
    private final OrderInfoMapper orderInfoMapper;

    /**
     * 微信支付回调
     * 接收平台收款的微信支付回调通知
     *
     * @param request HTTP请求
     * @return 响应微信
     * @author BlackJack
     * @date 2026-01-14
     * @update BlackJack 2026-01-15 改用HttpServletRequest直接读取body，避免@RequestBody解析问题
     */
    @PostMapping(value = "/notify/wechat")
    @Transactional(rollbackFor = Exception.class)
    public String wechatPayNotify(HttpServletRequest request) {
        log.info("【平台支付回调】========== 开始处理微信支付回调 ==========");
        log.info("【平台支付回调】请求URI: {}", request.getRequestURI());
        log.info("【平台支付回调】Content-Type: {}", request.getContentType());
        log.info("【平台支付回调】Content-Length: {}", request.getContentLength());
        
        String xmlData = null;
        try {
            // 从请求中读取XML数据
            xmlData = readRequestBody(request);
            log.info("【平台支付回调】读取到XML数据, 长度={}", xmlData != null ? xmlData.length() : 0);
            if (xmlData != null && xmlData.length() < 2000) {
                log.info("【平台支付回调】XML内容: {}", xmlData);
            }
        } catch (IOException e) {
            log.error("【平台支付回调】读取请求体失败: {}", e.getMessage(), e);
            return WxPayNotifyResponse.fail("读取请求体失败");
        }
        
        if (StrUtil.isBlank(xmlData)) {
            log.error("【平台支付回调】请求体为空");
            return WxPayNotifyResponse.fail("请求体为空");
        }

        try {
            // 1. 验证配置是否有效
            log.info("【平台支付回调】步骤1: 验证配置是否有效");
            if (!configCache.isConfigValid()) {
                log.error("【平台支付回调】平台支付配置无效，无法处理回调");
                return WxPayNotifyResponse.fail("配置无效");
            }
            log.info("【平台支付回调】步骤1完成: 配置有效");

            // 2. 动态创建WxPayService解析回调
            log.info("【平台支付回调】步骤2: 解析回调XML");
            WxPayService wxPayService = createWxPayService();
            WxPayOrderNotifyResult result = wxPayService.parseOrderNotifyResult(xmlData);
            // SDK 验签后，仍必须核对通知的商户身份，不能仅信任 SUCCESS 字段。
            WechatCallbackValidator.validateIdentity(result, wxPayService.getConfig());
            log.info("【平台支付回调】步骤2完成: 解析成功, outTradeNo={}, transactionId={}, resultCode={}", 
                result.getOutTradeNo(), result.getTransactionId(), result.getResultCode());

            // 3. 验证回调结果
            String resultCode = result.getResultCode();
            if (!"SUCCESS".equals(resultCode)) {
                log.warn("【平台支付回调】回调结果非成功: errCode={}, errCodeDes={}", 
                    result.getErrCode(), result.getErrCodeDes());
                return WxPayNotifyResponse.fail("支付失败: " + result.getErrCodeDes());
            }

            // 4. 查询支付订单
            String payOrderNo = result.getOutTradeNo();
            log.info("【平台支付回调】步骤4: 查询支付订单, payOrderNo={}", payOrderNo);
            PaymentOrder paymentOrder = paymentOrderMapper.selectByPayOrderNo(payOrderNo);
            if (paymentOrder == null) {
                log.error("【平台支付回调】支付订单不存在: payOrderNo={}", payOrderNo);
                return WxPayNotifyResponse.fail("订单不存在");
            }
            log.info("【平台支付回调】步骤4完成: 找到支付订单, bizOrderNo={}, payStatus={}", 
                paymentOrder.getBizOrderNo(), paymentOrder.getPayStatus());

            // 金额和渠道核对必须位于幂等返回之前，防止不匹配通知被认可。
            WechatCallbackValidator.validateOrder(result, paymentOrder);
            // 5. 幂等检查 - 如果订单已支付成功，直接返回成功
            if (Integer.valueOf(PaymentStatus.SUCCESS.getCode()).equals(paymentOrder.getPayStatus())) {
                log.info("【平台支付回调】订单已处理，跳过: payOrderNo={}", payOrderNo);
                return WxPayNotifyResponse.success("已处理");
            }

            // 6. 查询业务订单
            log.info("【平台支付回调】步骤6: 查询业务订单, bizOrderNo={}", paymentOrder.getBizOrderNo());
            OrderInfo orderInfo = orderInfoMapper.selectByOrderNo(paymentOrder.getBizOrderNo());
            if (orderInfo == null) {
                log.error("【平台支付回调】业务订单不存在: bizOrderNo={}", paymentOrder.getBizOrderNo());
                return WxPayNotifyResponse.fail("业务订单不存在");
            }
            log.info("【平台支付回调】步骤6完成: 找到业务订单, userId={}, orderType={}, productId={}", 
                orderInfo.getUserId(), orderInfo.getOrderType(), orderInfo.getProductId());

            // 7. 更新支付订单状态
            log.info("【平台支付回调】步骤7: 更新支付订单状态");
            int updateCount = paymentOrderMapper.updatePaySuccess(payOrderNo, result.getTransactionId());
            if (updateCount == 0) {
                log.warn("【平台支付回调】更新支付订单状态失败，可能已被其他线程处理: payOrderNo={}", payOrderNo);
                // 重新查询确认状态
                paymentOrder = paymentOrderMapper.selectByPayOrderNo(payOrderNo);
                WechatCallbackValidator.validateOrder(result, paymentOrder);
                if (paymentOrder != null && paymentOrder.getPayStatus() == PaymentStatus.SUCCESS.getCode()) {
                    return WxPayNotifyResponse.success("已处理");
                }
                return WxPayNotifyResponse.fail("更新状态失败");
            }
            log.info("【平台支付回调】步骤7完成: 支付订单状态更新成功");

            // 8. 更新业务订单状态
            log.info("【平台支付回调】步骤8: 更新业务订单状态");
            orderInfo.setOrderStatus(OrderStatus.PAYED.getCode());
            orderInfo.setPayStatus(1); // 已支付
            orderInfo.setPayTime(LocalDateTime.now());
            orderInfo.setTransactionId(result.getTransactionId());  // 保存微信支付交易单号
            orderInfo.setUpdateTime(LocalDateTime.now());
            if (orderInfoMapper.updateById(orderInfo) < 1) {
                throw new IllegalStateException("业务订单更新失败");
            }
            log.info("【平台支付回调】步骤8完成: 业务订单状态更新成功");

            // 9. 增加回调次数统计
            paymentOrderMapper.incrementCallbackCount(payOrderNo);

            // 10. 重新查询支付订单（获取更新后的状态）
            paymentOrder = paymentOrderMapper.selectByPayOrderNo(payOrderNo);
            paymentOrder.setThirdPayNo(result.getTransactionId());
            paymentOrder.setPayStatus(PaymentStatus.SUCCESS.getCode());
            // 保存微信交易号到channelTradeNo，用于后续虚拟发货上报
            paymentOrder.setChannelTradeNo(result.getTransactionId());
            paymentOrder.setUpdateTime(LocalDateTime.now());
            if (paymentOrderMapper.updateById(paymentOrder) < 1) {
                throw new IllegalStateException("支付交易信息更新失败");
            }

            // 11. 复用现有的回调分发逻辑，根据orderType分发到对应处理器
            log.info("【平台支付回调】步骤11: 分发支付成功回调: payOrderNo={}, bizOrderNo={}, orderType={}", 
                payOrderNo, paymentOrder.getBizOrderNo(), orderInfo.getOrderType());
            paymentSuccessDispatcher.dispatch(orderInfo, paymentOrder);

            log.info("【平台支付回调】========== 处理成功: payOrderNo={}, thirdPayNo={} ==========", 
                payOrderNo, result.getTransactionId());
            return WxPayNotifyResponse.success("处理成功");

        } catch (WxPayException e) {
            log.error("【平台支付回调】解析XML失败: {}", e.getMessage(), e);
            return WxPayNotifyResponse.fail("解析失败: " + e.getMessage());
        } catch (Exception e) {
            // 异常被转换为回调失败响应时，也必须回滚此前的订单更新。
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            log.error("【平台支付回调】处理异常: {}", e.getMessage(), e);
            return WxPayNotifyResponse.fail("处理异常: " + e.getMessage());
        }
    }
    
    /**
     * 从HttpServletRequest读取请求体
     *
     * @param request HTTP请求
     * @return 请求体字符串
     * @throws IOException IO异常
     * @author BlackJack
     * @date 2026-01-15
     */
    private String readRequestBody(HttpServletRequest request) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }

    /**
     * 动态创建WxPayService
     * 使用平台支付配置，而非application.yml中的配置
     *
     * @return WxPayService实例
     * @author BlackJack
     * @date 2026-01-14
     */
    private WxPayService createWxPayService() {
        PlatformPayConfig config = configCache.getConfig();

        WxPayConfig payConfig = new WxPayConfig();
        payConfig.setAppId(config.getAppId());
        payConfig.setMchId(config.getMchId());
        payConfig.setMchKey(config.getApiKey());
        // 沙箱模式设置
        payConfig.setUseSandboxEnv(config.getInterfaceMode() != null && config.getInterfaceMode() == 1);

        WxPayService wxPayService = new WxPayServiceImpl();
        wxPayService.setConfig(payConfig);
        return wxPayService;
    }
}
