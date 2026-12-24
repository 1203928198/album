package com.example.ht.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 图片检索返回类
 * @author Truman
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SearchImageResult {

    /**
     * 相似商品id列表
     */
    private List<Long> ids;

    /**
     * 是否还有下一页
     */
    private Boolean hasMore;
}
