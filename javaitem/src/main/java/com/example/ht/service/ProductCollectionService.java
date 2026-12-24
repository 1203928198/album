package com.example.ht.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.entity.ProductCollection;

public interface ProductCollectionService extends IService<ProductCollection> {

    Boolean isCollected(Long userId, Long productId);

}
