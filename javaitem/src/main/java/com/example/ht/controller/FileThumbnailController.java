package com.example.ht.controller;

import com.example.ht.service.ImageThumbnailService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;

/**
 * 商品列表与店铺招牌图的按需缩略图服务。
 * 原图保留不动，缩略图仅首次访问时生成并写入 uploads/.thumb，后续直接命中本地文件缓存。
 */
@RestController
@RequiredArgsConstructor
public class FileThumbnailController {
    private final ImageThumbnailService imageThumbnailService;

    /**
     * 外部访问路径：/api/files/thumb/{width}/images/{relative-path}
     * 同时保留 /api 前缀匹配，兼容现有反向代理与本地启动方式。
     */
    @GetMapping({"/files/thumb/**", "/api/files/thumb/**"})
    public ResponseEntity<?> serveThumbnail(HttpServletRequest request) {
        return imageThumbnailService.serve(request.getRequestURI());
    }
}
