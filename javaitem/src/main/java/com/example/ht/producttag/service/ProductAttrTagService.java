package com.example.ht.producttag.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.producttag.dto.ProductAttrTagCreateDTO;
import com.example.ht.producttag.dto.ProductAttrTagUpdateDTO;
import com.example.ht.producttag.entity.ProductAttrTag;
import com.example.ht.producttag.vo.ProductAttrTagVO;

import java.util.List;

public interface ProductAttrTagService extends IService<ProductAttrTag> {
    List<ProductAttrTagVO> listForUser(Long userId, String type, String scope);

    ProductAttrTagVO createForUser(Long userId, ProductAttrTagCreateDTO dto);

    ProductAttrTagVO updateForUser(Long userId, Long id, ProductAttrTagUpdateDTO dto);

    boolean deleteForUser(Long userId, Long id);
}
