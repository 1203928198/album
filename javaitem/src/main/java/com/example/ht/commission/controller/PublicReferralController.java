package com.example.ht.commission.controller;

import com.example.ht.commission.mapper.UserReferralMapper;
import com.example.ht.user.service.WeChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@Slf4j
@RestController
@RequestMapping("/public/referral")
@RequiredArgsConstructor
public class PublicReferralController {

    private final UserReferralMapper userReferralMapper;
    private final WeChatService weChatService;

    @GetMapping("/{referralCode}")
    public ResponseEntity<String> openReferral(@PathVariable String referralCode) {
        if (userReferralMapper.selectByReferralCode(referralCode) == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .cacheControl(CacheControl.noStore())
                    .body("推荐链接无效");
        }

        String urlLink = weChatService.generateUrlLink("pages/index/index", "ref=" + referralCode);
        if (urlLink == null || urlLink.isEmpty()) {
            log.error("推荐链接跳转失败，微信 URL Link 生成失败，referralCode: {}", referralCode);
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .cacheControl(CacheControl.noStore())
                    .body("推荐链接暂时不可用，请稍后重试");
        }

        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(urlLink))
                .cacheControl(CacheControl.noStore())
                .build();
    }
}
