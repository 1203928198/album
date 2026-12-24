package com.example.ht.canal;

import lombok.Data;

import javax.persistence.Column;

/**
 * sys_product 表 Canal binlog 行数据 DTO
 *
 * <p>供 canal-spring-boot-starter 进行列到实体的映射：该 starter 按字段名精确匹配列名，
 * 不做下划线/驼峰转换，因此下划线列名需通过 {@link Column} 注解显式声明
 * （否则如 create_user_id 列无法映射到 createUserId 字段）。
 * 完整商品数据由 {@link ProductCanalHandler} 按主键回查数据库获得。
 */
@Data
public class CanalProduct {

    /** 商品ID */
    private Long id;

    @Column(name = "source_type")
    private Integer sourceType;

    /** 逻辑删除标记：0-未删除，1-已删除 */
    private Integer deleted;

    /** 创建人ID（用于清除该用户的供应商缓存） */
    @Column(name = "create_user_id")
    private Long createUserId;
}
