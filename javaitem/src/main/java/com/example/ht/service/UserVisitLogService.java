package com.example.ht.service;

import com.alibaba.fastjson.JSONObject;
import com.example.ht.dto.ProductVisitLogRequest;
import com.example.ht.dto.ShopVisitLogRequest;

import javax.servlet.http.HttpServletRequest;

public interface UserVisitLogService {
    boolean logShopVisit(Long visitorUserId, Long shopUserId, ShopVisitLogRequest requestBody, HttpServletRequest request);

    /**
     * 记录商品浏览（user_visit_log.visit_type=1，target_id=商品ID），用于"看货人数"统计。
     * 同一访客 10 分钟内浏览同一商品只记一次（Redis 去重，异常降级放行）。
     */
    boolean logProductVisit(Long visitorUserId, ProductVisitLogRequest requestBody, HttpServletRequest request);

    /**
     * 获取店铺访问次数
     * 返回 JSONObject 包含店铺访问次数{"visitCount": 0}
     * @param userId
     * @return
     */
    JSONObject getShopVisitCount(Long userId);
}
