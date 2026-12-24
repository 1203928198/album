package com.example.ht.canal;

import lombok.Data;

/**
 * product_category 表 Canal binlog 行数据 DTO
 *
 * <p>字段名与 product_category 表列名保持一致，供 canal-spring-boot-starter 进行列到实体的映射
 * （该 starter 按字段名精确匹配列名，不做下划线/驼峰转换）。
 * 完整分类数据由 {@link ProductCategoryCanalHandler} 按主键回查数据库获得。
 */
@Data
public class CanalProductCategory {

    /** 分类ID */
    private Long id;
}
