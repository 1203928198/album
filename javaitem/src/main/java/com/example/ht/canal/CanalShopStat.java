package com.example.ht.canal;

import lombok.Data;

import javax.persistence.Column;

/**
 * shop_stat 表 Canal binlog 行数据 DTO
 *
 * <p>供 canal-spring-boot-starter 进行列到实体的映射：该 starter 按字段名精确匹配列名，
 * 不做下划线/驼峰转换，因此下划线列名需通过 {@link Column} 注解显式声明。</p>
 *
 * <p>统计刷新只需要主键 {@code shop_id}：由它反查 {@code shop_info} 得到店主 userId，
 * 再回查 {@code shop_stat} 行并现算粉丝数，最终 upsert {@code shop_stat_view}（文档 _id = userId）。
 * 其余统计列（人气值 / 人气基数 / 商品数 / 今日动态等）由刷新链路在异步线程内回查数据库取得，
 * 避免 binlog 行与库中最新值不一致。因此本 DTO 只声明用到的列。</p>
 */
@Data
public class CanalShopStat {

    /** 店铺ID（shop_stat 主键） */
    @Column(name = "shop_id")
    private Long shopId;
}
