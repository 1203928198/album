package com.example.ht.product.service;

import com.example.ht.product.document.ProductCategoryDocument;
import com.example.ht.product.entity.ProductCategory;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 商品分类 ES 服务接口
 */
public interface ProductCategoryEsService {

    /**
     * 批量同步分类到 ES
     */
    void syncCategories(List<ProductCategory> categories);

    /**
     * 同步单个分类到 ES
     */
    void syncCategory(ProductCategory category);

    /**
     * 刷新分类索引，让刚写入的文档立即可见（批量写入默认要等 refresh 间隔）。
     * 开关关闭或刷新失败只记日志，不抛异常。
     */
    void refreshCategoryIndex();

    /**
     * 根据用户ID和级别查询分类
     */
    List<ProductCategoryDocument> getCategoriesByLevel(Long userId, Integer level);

    /**
     * 根据用户ID查询所有分类
     */
    List<ProductCategoryDocument> getCategoriesByUserId(Long userId);

    /**
     * 根据用户ID和父分类ID查询子分类
     */
    List<ProductCategoryDocument> getSubCategories(Long userId, Long parentId);

    /**
     * 批量统计一级分类下的二级分类数量（ES terms 聚合一次查询，代替 MySQL 的 N+1/批量 GROUP BY）
     *
     * @param userId    用户ID
     * @param parentIds 一级分类ID列表
     * @return key=一级分类id, value=该一级分类下的二级分类数量
     */
    Map<Long, Long> countChildrenByParentIds(Long userId, List<Long> parentIds);

    /**
     * 按分类 ID 批量查询分类名（一次 ES 查询）。
     *
     * <p>为什么需要它：商品文档里存在<b>跨店铺的分类引用</b>（历史搬家 / 一键转存会把来源店铺的
     * 分类 ID 带到目标店铺的商品上），此时按 userId 查分类是查不到的，必须按 ID 直查。</p>
     *
     * <p>ES 未启用 / 查询异常 / 未命中都只返回已有的部分（不抛异常）；
     * 查不到的 ID 不会出现在 Map 中，由调用方自行兜底展示。</p>
     *
     * @param ids 分类ID集合
     * @return key=分类ID，value=分类名
     */
    Map<Long, String> getCategoryNamesByIds(java.util.Collection<Long> ids);

    /**
     * 批量判定给定分类 id 是否已存在于分类索引（{@code product_category}）。
     *
     * <p>用于「分类自身同步状态」：与数据库里的应同步分类清单做交集，得到每个分类是否已写入索引。
     * 内部走 {@code _mget} 按 id 批量取，<b>不受 ES {@code max_result_window} 限制</b>
     * （分类数可能超过 10000，用 search 的 from/size 深分页会直接报错）。</p>
     *
     * @param ids 待判定的分类 id 集合（通常为数据库应同步清单）
     * @return 其中已存在于索引的 id 集合；ES 未启用 / 分类开关关闭 / 查询失败时返回 {@code null}
     *         （调用方据此显示「分类索引不可用」，不降级数据库）
     */
    Set<Long> findExistingIds(Collection<Long> ids);

    /**
     * ES 分类索引文档总数（巡检数量比对用）。
     *
     * @return 文档数；ES 未启用 / 分类开关关闭 / 查询失败时返回 {@code null}
     */
    Long countAll();

    /**
     * 枚举 ES 分类索引全部文档 id（对账清洗残留用）。
     *
     * @return ES 侧全量 id；ES 未启用 / 分类开关关闭 / 查询失败时返回 {@code null}
     */
    Set<Long> findAllIds();

    /**
     * 删除分类
     */
    void deleteCategory(Long id);

    /**
     * 批量删除分类
     */
    void deleteCategories(List<Long> ids);

    /**
     * 删除所有数据（用于重建索引）
     */
    void deleteAll();

    // ==================== ES 采集兜底巡检：ES 侧水位 ====================

    /**
     * ES {@code product_category} 索引的主键水位：{@code max(id)} 聚合。
     *
     * @return ES 侧最大 id；ES 不可用 / 查询失败 / 索引为空时返回 {@code null}
     */
    Long maxId();

    /**
     * ES {@code product_category} 索引的更新时间水位：{@code max(updateTime)} 聚合。
     *
     * @return ES 侧最大 updateTime；ES 不可用 / 查询失败 / 为空时返回 {@code null}
     */
    java.time.LocalDateTime maxUpdateTime();
}
