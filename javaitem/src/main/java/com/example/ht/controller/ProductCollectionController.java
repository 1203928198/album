package com.example.ht.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.Result;
import com.example.ht.entity.ProductCollection;
import com.example.ht.service.ProductCollectionService;
import com.example.ht.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

@RestController
@RequestMapping("/productCollection")
@RequiredArgsConstructor
public class ProductCollectionController {

    private final ProductCollectionService productCollectionService;
    private final JwtUtil jwtUtil;

    private String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }

    @RequestMapping("/add")
    public Result<Boolean> add(@Valid @RequestBody ProductCollection productCollection, HttpServletRequest request) {
        String token = extractToken(request);
        if (token == null) {
            return Result.error(401, "未登录");
        }

        Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
        productCollection.setUserId(userId);
        return Result.success(productCollectionService.save(productCollection));
    }

    @RequestMapping("/delete")
    public Result<Boolean> delete(@Valid @RequestBody ProductCollection productCollection, HttpServletRequest request) {
        String token = extractToken(request);
        if (token == null) {
            return Result.error(401, "未登录");
        }

        Long userId = Long.valueOf(jwtUtil.getUserIdFromToken(token));
        productCollection.setUserId(userId);
        return Result.success(productCollectionService.remove(new LambdaQueryWrapper<ProductCollection>()
                .eq(ProductCollection::getUserId, productCollection.getUserId())
                .eq(ProductCollection::getProductId, productCollection.getProductId())));
    }

}
