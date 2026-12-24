package com.example.ht.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.Result;
import com.example.ht.dto.ProductVisitLogRequest;
import com.example.ht.dto.ShopVisitLogRequest;
import com.example.ht.entity.UserVisitLog;
import com.example.ht.mapper.UserVisitLogMapper;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.UserVisitLogService;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopInfoMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.security.PermitAll;
import javax.servlet.http.HttpServletRequest;
import java.time.LocalDate;

@Slf4j
@RestController
@RequestMapping("/visit")
@RequiredArgsConstructor
public class VisitLogController {

    private final UserVisitLogService userVisitLogService;

    @PermitAll
    @PostMapping("/shop")
    public Result<Boolean> logShopVisit(@RequestBody(required = false) ShopVisitLogRequest requestBody,
                                        HttpServletRequest request) {
        Long shopUserId = requestBody != null ? requestBody.getShopUserId() : null;
        if (shopUserId == null) {
            return Result.error(400, "shopUserId不能为空");
        }

        Long visitorUserId = SecurityUserUtil.currentUserIdOrNull();
        boolean res = userVisitLogService.logShopVisit(visitorUserId, shopUserId, requestBody, request);
        return Result.success(res);
    }

    /**
     * 商品浏览上报（用于"看货人数"统计）
     * visit_type=1，target_id=商品ID；同一访客 10 分钟内浏览同一商品只记一次。
     */
    @PermitAll
    @PostMapping("/product")
    public Result<Boolean> logProductVisit(@RequestBody(required = false) ProductVisitLogRequest requestBody,
                                           HttpServletRequest request) {
        Long productId = requestBody != null ? requestBody.getProductId() : null;
        if (productId == null) {
            return Result.error(400, "productId不能为空");
        }

        Long visitorUserId = SecurityUserUtil.currentUserIdOrNull();
        boolean res = userVisitLogService.logProductVisit(visitorUserId, requestBody, request);
        return Result.success(res);
    }


}

