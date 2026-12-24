package com.example.ht.canal;

import lombok.Data;

import javax.persistence.Column;

/**
 * user_follow 表 Canal binlog 行数据 DTO
 *
 * <p>供 canal-spring-boot-starter 进行列到实体的映射：该 starter 按字段名精确匹配列名，
 * 不做下划线/驼峰转换，因此下划线列名需通过 {@link Column} 注解显式声明。</p>
 *
 * <p>关注/取关会影响<b>被关注者</b>的粉丝数，因此统计刷新只关心
 * {@code following_id}（= {@code shop_stat_view} 文档的 {@code _id}）。</p>
 */
@Data
public class CanalUserFollow {

    /** 主键ID */
    private Long id;

    /** 关注者用户ID（粉丝） */
    @Column(name = "follower_id")
    private Long followerId;

    /** 被关注者用户ID：粉丝数统计口径为 following_id = userId，即该用户需刷新统计 */
    @Column(name = "following_id")
    private Long followingId;

    /** 关注状态：1-关注，0-取消关注 */
    private Integer status;
}
