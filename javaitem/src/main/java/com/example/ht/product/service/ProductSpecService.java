package com.example.ht.product.service;

import com.example.ht.product.dto.ProductSpecGroupedDTO;
import com.example.ht.product.dto.ProductSpecRequest;

import java.util.List;
import java.util.Map;

public interface ProductSpecService {
    void saveProductSpecs(ProductSpecRequest request);
    void updateProductSpecs(ProductSpecRequest request);
    ProductSpecGroupedDTO getProductSpecsGrouped(Long productId);
    Map<String, List<ProductSpecGroupedDTO.SpecColorGroup>> getSpecsGroupedByRule(Long productId);
    Map<String, List<ProductSpecGroupedDTO.ProductSpecDetail>> getSpecsGroupedByColor(Long productId);
    List<ProductSpecGroupedDTO.ProductSpecDetail> getAllSpecs(Long productId);
    List<String> getAllRules(Long productId);
    List<String> getAllColors(Long productId);
    void deleteProductSpecs(Long productId);
    boolean hasSpecs(Long productId);
}