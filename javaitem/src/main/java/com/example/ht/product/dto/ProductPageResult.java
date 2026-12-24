package com.example.ht.product.dto;

import com.example.ht.product.entity.Product;
import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProductPageResult {
    private Integer page;
    private Integer size;
    private Long total;
    private List<Product> products;

    // 计算总页数
    public Integer getTotalPages() {
        if (size == null || size <= 0 || total == null) {
            return 0;
        }
        return (int) Math.ceil((double) total / size);
    }
}