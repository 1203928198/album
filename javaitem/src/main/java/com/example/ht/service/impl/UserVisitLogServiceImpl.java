package com.example.ht.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.example.ht.dto.ProductVisitLogRequest;
import com.example.ht.dto.ShopVisitLogRequest;
import com.example.ht.entity.UserVisitLog;
import com.example.ht.mapper.UserVisitLogMapper;
import com.example.ht.service.UserVisitLogService;
import com.example.ht.shopstat.dto.ShopStatDTO;
import com.example.ht.shopstat.service.ShopStatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserVisitLogServiceImpl implements UserVisitLogService {
    private final ShopStatService shopStatService;
    private final StringRedisTemplate stringRedisTemplate;
    private final UserVisitLogMapper userVisitLogMapper;

    /** 店铺访问防抖 key 前缀：visit:dedup:{u:userId | ip:IP}:{shopUserId} */
    private static final String VISIT_DEDUP_KEY_PREFIX = "visit:dedup:";
    /** 商品浏览去重时间窗口：同一访客 10 分钟内浏览同一商品只记一次 */
    private static final long VISIT_DEDUP_WINDOW_MINUTES = 10L;
    /** 店铺访问防抖窗口（毫秒）：只吸收同一次进入产生的重复请求，不做跨访客去重 */
    private static final long VISIT_DEBOUNCE_WINDOW_MILLIS = 500L;
    /** 商品浏览去重 key 前缀：visit:dedup:product:{u:userId | ip:IP}:{productId} */
    private static final String PRODUCT_VISIT_DEDUP_KEY_PREFIX = "visit:dedup:product:";
    /** user_visit_log.visit_type：1=商品浏览，2=店铺访问 */
    private static final int PRODUCT_VISIT_TYPE = 1;

    @Override
    public boolean logShopVisit(Long visitorUserId, Long shopUserId, ShopVisitLogRequest requestBody, HttpServletRequest request) {
        if (shopUserId == null) {
            return true;
        }
        // 接口层防抖：登录用户按 userId，未登录按 IP；毫秒级窗口只吸收同一次进入产生的重复请求
        //（如 onLoad 与网络层重发），不再做跨访客去重，任何时间间隔的再次访问都会正常计数。
        String visitorKey = visitorUserId != null
                ? "u:" + visitorUserId
                : "ip:" + (StringUtils.hasText(extractClientIp(request)) ? extractClientIp(request) : "unknown");
        String dedupKey = VISIT_DEDUP_KEY_PREFIX + visitorKey + ":" + shopUserId;
        try {
            Boolean firstVisit = stringRedisTemplate.opsForValue()
                    .setIfAbsent(dedupKey, "1", VISIT_DEBOUNCE_WINDOW_MILLIS, TimeUnit.MILLISECONDS);
            if (Boolean.FALSE.equals(firstVisit)) {
                log.debug("店铺访问防抖命中，跳过计数: key={}", dedupKey);
                return true;
            }
        } catch (Exception e) {
            // Redis 异常时降级放行，不阻断访问路径
            log.warn("店铺访问防抖失败，降级放行: shopUserId={}", shopUserId, e);
        }

        String pageUrl = requestBody != null ? requestBody.getPageUrl() : null;
        String referrerUrl = requestBody != null ? requestBody.getReferrerUrl() : null;
        String deviceType = requestBody != null ? requestBody.getDeviceType() : null;
        String userAgent = request != null ? request.getHeader("User-Agent") : null;
        String ipAddress = extractClientIp(request);

        // 请求路径只写 Redis 人气增量 + 投递 MQ，由批量消费端降频落库明细（user_visit_log）
        // 第二参为店主 userId（recordShopVisit 内部按 userId 解析店铺ID）
        shopStatService.recordShopVisit(visitorUserId, shopUserId, pageUrl, referrerUrl,
                deviceType, userAgent, ipAddress);
        return true;
    }



    @Override
    public boolean logProductVisit(Long visitorUserId, ProductVisitLogRequest requestBody, HttpServletRequest request) {
        Long productId = requestBody != null ? requestBody.getProductId() : null;
        if (productId == null) {
            return true;
        }
        // 同一访客 10 分钟内浏览同一商品只记一次（店铺访问已改为毫秒级防抖，此处保持原去重策略）
        String visitorKey = visitorUserId != null
                ? "u:" + visitorUserId
                : "ip:" + (StringUtils.hasText(extractClientIp(request)) ? extractClientIp(request) : "unknown");
        String dedupKey = PRODUCT_VISIT_DEDUP_KEY_PREFIX + visitorKey + ":" + productId;
        try {
            Boolean firstVisit = stringRedisTemplate.opsForValue()
                    .setIfAbsent(dedupKey, "1", VISIT_DEDUP_WINDOW_MINUTES, TimeUnit.MINUTES);
            if (Boolean.FALSE.equals(firstVisit)) {
                log.debug("商品浏览去重命中，跳过计数: key={}", dedupKey);
                return true;
            }
        } catch (Exception e) {
            log.warn("商品浏览去重失败，降级放行: productId={}", productId, e);
        }

        try {
            UserVisitLog visitLog = new UserVisitLog();
            visitLog.setUserId(visitorUserId);
            visitLog.setVisitType(PRODUCT_VISIT_TYPE);
            visitLog.setTargetId(productId);
            visitLog.setPageUrl(requestBody.getPageUrl());
            visitLog.setReferrerUrl(requestBody.getReferrerUrl());
            visitLog.setDeviceType(requestBody.getDeviceType());
            visitLog.setUserAgent(request != null ? request.getHeader("User-Agent") : null);
            visitLog.setIpAddress(extractClientIp(request));
            visitLog.setVisitDate(LocalDate.now());
            visitLog.setCreateTime(LocalDateTime.now());
            userVisitLogMapper.insert(visitLog);
            return true;
        } catch (Exception e) {
            // 埋点失败不影响用户浏览商品主流程
            log.warn("商品浏览埋点写入失败: productId={}", productId, e);
            return false;
        }
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) return null;
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.trim().isEmpty()) {
            int commaIndex = forwarded.indexOf(',');
            return commaIndex > 0 ? forwarded.substring(0, commaIndex).trim() : forwarded.trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.trim().isEmpty()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }

    @Override
    public JSONObject getShopVisitCount(Long userId) {
        ShopStatDTO stat = shopStatService.getByUserId(userId);
        JSONObject result = new JSONObject();
        result.put("visitCount", stat.getDisplayPopularity());
        return result;
    }
}
