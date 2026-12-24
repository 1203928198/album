package com.example.ht.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.entity.ProductCollection;
import com.example.ht.mapper.ProductCollectionMapper;
import com.example.ht.service.ProductCollectionService;
import org.springframework.stereotype.Service;

@Service
public class ProductCollectionServiceImpl extends ServiceImpl<ProductCollectionMapper, ProductCollection> implements ProductCollectionService {

    @Override
    public Boolean isCollected(Long userId, Long productId) {
        return count(new LambdaQueryWrapper<ProductCollection>()
                .eq(ProductCollection::getUserId, userId)
                .eq(ProductCollection::getProductId, productId)) > 0;
    }

}
