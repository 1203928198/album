package com.example.ht.product.dto;

/**
 * 商品刷新请求
 *
 * <p>常规刷新（刷到顶部）不传任何字段；「刷新至指定位置」传 targetProductId + position，
 * 后端会把商品的时间字段设为目标商品对应时间的前/后 1 秒，使其在当前排序口径的列表中
 * 正好落在目标商品的前面/后面。
 *
 * <p>sortType=created（按发布时间排序）时位置由 create_time 决定，且仅允许同一（今天）时间组内
 * 移动；默认（空或 updated，按更新时间排序）只动 update_time、不受时间组限制。
 *
 * @author bugfix_wpq
 * @since 2026-10-23
 */
public class ProductRefreshRequest {

    /**
     * 目标商品ID（参照商品，必须与被刷新商品属于同一用户且已发布）
     */
    private Long targetProductId;

    /**
     * 相对目标商品的位置：before=其前面（更靠顶），after=其后面
     */
    private String position;

    /**
     * 排序口径：created=按发布时间排序（写 create_time、限同组）；
     * 空/updated=按更新时间排序（默认，写 update_time）
     */
    private String sortType;

    public Long getTargetProductId() {
        return targetProductId;
    }

    public void setTargetProductId(Long targetProductId) {
        this.targetProductId = targetProductId;
    }

    public String getPosition() {
        return position;
    }

    public void setPosition(String position) {
        this.position = position;
    }

    public String getSortType() {
        return sortType;
    }

    public void setSortType(String sortType) {
        this.sortType = sortType;
    }
}
