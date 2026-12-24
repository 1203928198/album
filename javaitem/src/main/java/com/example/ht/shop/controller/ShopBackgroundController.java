package com.example.ht.shop.controller;

import com.example.ht.shop.dto.ShopBackgroundResource;
import com.example.ht.shop.service.ShopService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;

/**
 * 店铺背景图公开读取接口。
 *
 * 路径放在 /files 下，可直接作为 uni-app image 的 src 使用，不依赖登录 token。
 */
@Slf4j
@RestController
@RequestMapping("/files/shop-background")
@RequiredArgsConstructor
@Tag(name = "ShopBackground", description = "店铺背景图公开读取接口")
public class ShopBackgroundController {
    private static final CacheControl BACKGROUND_CACHE =
            CacheControl.noCache().cachePublic().mustRevalidate();

    private final ShopService shopService;

    @GetMapping("/user/{userId}")
    @Operation(summary = "按店主用户ID获取店铺背景图")
    public ResponseEntity<?> backgroundByUserId(@PathVariable Long userId, HttpServletRequest request) {
        return buildResponse(shopService.backgroundByUserId(userId), request);
    }

    @GetMapping("/link/{link}")
    @Operation(summary = "按店铺链接获取店铺背景图")
    public ResponseEntity<?> backgroundByLink(@PathVariable String link, HttpServletRequest request) {
        return buildResponse(shopService.backgroundByLink(link), request);
    }

    private ResponseEntity<?> buildResponse(ShopBackgroundResource background, HttpServletRequest request) {
        if (background == null) {
            return ResponseEntity.notFound().build();
        }
        if (!background.hasLocalFile()) {
            return redirectToFallback(background.getFallbackUrl());
        }

        try {
            String etag = "\"" + background.getVersion() + "\"";
            String ifNoneMatch = request.getHeader(HttpHeaders.IF_NONE_MATCH);
            if (etag.equals(ifNoneMatch)) {
                return ResponseEntity.status(HttpStatus.NOT_MODIFIED)
                        .cacheControl(BACKGROUND_CACHE)
                        .eTag(etag)
                        .build();
            }

            MediaType mediaType;
            try {
                mediaType = MediaType.parseMediaType(background.getContentType());
            } catch (Exception ignore) {
                mediaType = MediaType.IMAGE_JPEG;
            }
            Resource body = new FileSystemResource(background.getFilePath());
            return ResponseEntity.ok()
                    .cacheControl(BACKGROUND_CACHE)
                    .eTag(etag)
                    .lastModified(Files.getLastModifiedTime(background.getFilePath()).toMillis())
                    .contentType(mediaType)
                    .contentLength(Files.size(background.getFilePath()))
                    .header("X-Content-Type-Options", "nosniff")
                    .body(body);
        } catch (IOException e) {
            log.warn("读取店铺背景图失败: {}", background.getFilePath(), e);
            return redirectToFallback(background.getFallbackUrl());
        }
    }

    private ResponseEntity<?> redirectToFallback(String fallbackUrl) {
        if (fallbackUrl == null || fallbackUrl.trim().isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        try {
            return ResponseEntity.status(HttpStatus.FOUND)
                    .cacheControl(BACKGROUND_CACHE)
                    .location(URI.create(fallbackUrl))
                    .build();
        } catch (IllegalArgumentException e) {
            log.warn("店铺背景图回退地址无效: {}", fallbackUrl);
            return ResponseEntity.notFound().build();
        }
    }
}
