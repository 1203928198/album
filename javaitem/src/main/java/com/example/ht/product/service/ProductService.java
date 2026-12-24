package com.example.ht.product.service;

import com.example.ht.common.PageResult;
import com.example.ht.dto.ProductImageSearchDTO;
import com.example.ht.dto.ProductImageSearchResultDTO;
import com.example.ht.dto.ProductSearchQueryDTO;
import com.example.ht.dto.ProductSearchResultDTO;
import com.example.ht.product.dto.*;
import com.example.ht.product.entity.Product;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 商品服务接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface ProductService {
    boolean canReadProduct(Product product, Long userId);
    void prepareFeedbackSearchResults(List<Product> products, Long viewer);
    
    /**
     * 添加商品
     * 
     * @param request 商品请求
     * @param userId 用户ID
     * @return 商品ID
     */
    Long addProduct(ProductRequest request, Long userId);
    
    /**
     * 更新商品
     * 
     * @param id 商品ID
     * @param request 商品请求
     * @param userId 用户ID
     * @return 是否成功
     */
    boolean updateProduct(Long id, ProductRequest request, Long userId);
    
    /**
     * 删除商品
     * 
     * @param id 商品ID
     * @param userId 用户ID
     * @return 是否成功
     */
    boolean deleteProduct(Long id, Long userId);
    
    /**
     * 根据ID查询商品
     * 
     * @param id 商品ID
     * @return 商品信息
     */
    Product getProductById(Long id);

    ProductDetailDTO getProductDetailById(Long id);

    /** 给商品实体补运费摘要文案（详情页提前展示） */
    void fillShippingSummaryOnProduct(Product product);

    /**
     * 查询商品
     *
     * @return 商品信息
     */
    ProductPageResult getProductslist(Integer page, Integer size, Long userId, String searchWords,
                                      String sortType, Boolean priceAscending,
                                      String startTime, String endTime,
                                      String sourceList, String categoryList,Boolean includeSelf);

    /**
     * 查询商品列表（ES 优先版）
     * <p>
     * 当 ES 查询开关（elasticsearchConfig.enabled && elasticsearchConfig.productEnabled）开启时，
     * 优先通过 Elasticsearch（索引 products）查询关注用户（含自己）的商品列表；
     * 若开关未开启或 ES 查询异常，自动降级走数据库查询（原 getProductslist 逻辑，不做任何改动）。
     *
     * @param page          页码，从1开始
     * @param size          每页大小
     * @param userId        当前用户ID
     * @param searchWords   搜索关键词
     * @param sortType      排序类型（comprehensive/price/time）
     * @param priceAscending 价格是否升序
     * @param startTime     开始时间
     * @param endTime       结束时间
     * @param sourceList    来源列表（逗号分隔）
     * @param categoryList  分类列表（逗号分隔）
     * @param includeSelf   是否包含自己
     * @return 商品分页结果
     */
    ProductPageResult getProductslistWithEs(Integer page, Integer size, Long userId, String searchWords,
                                            String sortType, Boolean priceAscending,
                                            String startTime, String endTime,
                                            String sourceList, String categoryList, Boolean includeSelf);

    /**
     * 查询店铺上新商品（直走 ES）
     * <p>
     * 直接通过 Elasticsearch（索引 products，按创建时间倒序）查询。
     */
    ProductPageResult getNewProductsWithEs(Long shopUserId, Long currentUserId, String keyword, Integer page, Integer size);

    ProductPageResult getNewProductsWithEs(Long shopUserId, Long currentUserId, String keyword,
                                           String startTime, String endTime,
                                           String sourceList, String categoryList,
                                           Integer page, Integer size);

    /**
     * 需求11.1-28：店铺上新商品列表（ES 优先版）+ 可选品牌筛选。
     *
     * <p>{@code brand} 为 null / 空白时行为与上面 9 参重载<b>完全一致</b>（照旧直走 ES）；
     * 非空时走带品牌过滤的数据库查询 —— 品牌筛选取的是商品名，ES 文档侧不做该字段筛选，
     * 因此不做"ES 全量拉回来再内存过滤"（那会算错 total 与分页）。</p>
     */
    ProductPageResult getNewProductsWithEs(Long shopUserId, Long currentUserId, String keyword,
                                           String startTime, String endTime,
                                           String sourceList, String categoryList,
                                           String brand,
                                           Integer page, Integer size);

    /**
     * 查询店铺商品（按价格排序，直走 ES）
     * <p>
     * 直接通过 Elasticsearch（索引 products，按价格排序）查询。
     */
    ProductPageResult getProductsByPriceWithEs(Long shopUserId, Long currentUserId, String keyword, Boolean ascending,
                                               Integer page, Integer size);

    ProductPageResult getProductsByPriceWithEs(Long shopUserId, Long currentUserId, String keyword, Boolean ascending,
                                               String startTime, String endTime,
                                               String sourceList, String categoryList,
                                               Integer page, Integer size);

    /**
     * 需求11.1-28：店铺商品列表（价格排序，ES 优先版）+ 可选品牌筛选。语义同上。
     */
    ProductPageResult getProductsByPriceWithEs(Long shopUserId, Long currentUserId, String keyword, Boolean ascending,
                                               String startTime, String endTime,
                                               String sourceList, String categoryList,
                                               String brand,
                                               Integer page, Integer size);

    /**
     * 查询店铺商品列表（综合排序，直走 ES）
     * <p>
     * 直接通过 Elasticsearch（索引 products，置顶优先 + 更新时间倒序）查询。
     */
    ProductPageResult getMyShopProductsByUserIdWithEs(Long shopUserId, Long currentUserId, String keyword,
                                                      String startTime, String endTime,
                                                      String sourceList, String categoryList,
                                                      Integer page, Integer size);

    /**
     * 需求11.1-28：店铺商品列表（综合排序，ES 优先版）+ 可选品牌筛选。语义同上。
     */
    ProductPageResult getMyShopProductsByUserIdWithEs(Long shopUserId, Long currentUserId, String keyword,
                                                     String startTime, String endTime,
                                                     String sourceList, String categoryList,
                                                     String brand,
                                                     Integer page, Integer size);

    /**
     * 查询店铺商品（含置顶），按<b>更新时间</b>全局倒序（置顶优先 → updateTime 倒序）。
     *
     * <p>访客（分享）店铺页列表式"按更新时间排序"专用：与店主侧
     * {@link #getMyShopProductsExcludePinnedByUpdateTime} 同一套口径，区别只是这里不排除置顶商品。
     * 时间范围过滤按 updateTime 字段。</p>
     */
    ProductPageResult getMyShopProductsByUserIdWithEsByUpdateTime(Long shopUserId, Long currentUserId, String keyword,
                                                                 String startTime, String endTime,
                                                                 String sourceList, String categoryList,
                                                                 String brand,
                                                                 Integer page, Integer size);

    /**
     * 查询店铺普通商品（排除置顶商品），带分页。
     *
     * <p>置顶商品改由 {@code /product/user/{userId}/pinned} 单独分页下发给置顶区，
     * 这里只返回非置顶商品，避免置顶挤占普通区分页坑位、导致普通区每页条数达不到配置值。
     * 排序改为纯更新时间倒序（已无置顶参与）。
     */
    ProductPageResult getMyShopProductsExcludePinned(Long shopUserId, Long currentUserId, String keyword,
                                                    String startTime, String endTime,
                                                    String sourceList, String categoryList,
                                                    String brand,
                                                    Integer page, Integer size);

    /**
     * 查询店铺普通商品（排除置顶商品），按创建时间倒序。
     *
     * <p>列表式（风格4，带左侧日期列）专用：前端日期分组、日期分组落地页与服务端时间范围过滤
     * 全部以 createTime 为基准，列表排序必须同基准，否则被编辑/刷新过的商品会按 updateTime
     * 插到别的日期组中间，左侧日期列出现回跳（商品"穿插"、日期组顺序错乱）。
     * 排序以外与 {@link #getMyShopProductsExcludePinned} 完全一致。</p>
     */
    ProductPageResult getMyShopProductsExcludePinnedByCreated(Long shopUserId, Long currentUserId, String keyword,
                                                             String startTime, String endTime,
                                                             String sourceList, String categoryList,
                                                             String brand,
                                                             Integer page, Integer size);

    /**
     * 查询店铺普通商品（排除置顶商品），按<b>更新时间</b>全局倒序：updateTime 倒序 → createTime 决胜。
     *
     * <p>列表式（风格4，带左侧日期列）"按更新时间排序"专用：日期列的分组键改为"更新日期"
     * （updateTime 的天，前端同步调整），与服务端排序主键同源，服务端一次给出全局全序——
     * 日期组顺序不会错乱，跨页时同一日期组的组内顺序也不会被分页边界打断。
     * 时间范围过滤按 updateTime 字段。</p>
     */
    ProductPageResult getMyShopProductsExcludePinnedByUpdateTime(Long shopUserId, Long currentUserId, String keyword,
                                                                String startTime, String endTime,
                                                                String sourceList, String categoryList,
                                                                String brand,
                                                                Integer page, Integer size);

    /**
     * 查询店铺商品列表（综合排序 Lite 模式，ES 优先版）
     * <p>
     * 开关未开启或 ES 异常时自动降级走数据库查询（原 getMyShopProductsByUserIdLite 逻辑，不做任何改动）。
     */
    ProductPageResult getMyShopProductsByUserIdLiteWithEs(Long shopUserId, Long currentUserId, String keyword,
                                                          String startTime, String endTime,
                                                          String sourceList, String categoryList,
                                                          Integer page, Integer size);

    /**
     * 统计店铺商品总数（ES 优先版）
     * <p>
     * 开关未开启或 ES 异常时自动降级走数据库查询（原 countMyShopProductsByUserId 逻辑，不做任何改动）。
     */
    long countMyShopProductsByUserIdWithEs(Long shopUserId, Long currentUserId, String keyword,
                                           String startTime, String endTime,
                                           String sourceList, String categoryList);

    /**
     * 查询用户置顶商品列表（分页，直走 ES）
     * <p>
     * 直接通过 Elasticsearch（索引 products）查询已上架且置顶的商品。
     */
    ProductPageResult getPinnedProductsByUserIdWithEs(Long shopUserId, Long currentUserId, Integer page, Integer size);

    /**
     * 查询新上架商品列表（分页，ES 优先版）
     * <p>
     * 开关未开启或 ES 异常时自动降级走数据库查询（原 getNewProductsPaged 逻辑，不做任何改动）。
     */
    ProductPageResult getNewProductsPagedWithEs(Integer page, Integer size, Long userId);

    /**
     * 查询关注用户商品列表（首页全部商品，ES 优先版）
     * <p>
     * 开关未开启或 ES 异常时自动降级走数据库查询（原 productListIndexAll 逻辑，不做任何改动）。
     */
    ProductPageResult productListIndexAllWithEs(Integer page, Integer size, Long userId, Boolean lite);

    /**
     * 查询新上架商品列表（分页）
     * 按创建时间倒序，最新的商品排在前面
     *
     * @param page 页码，从1开始
     * @param size 每页大小
     * @return 分页商品列表
     * @author ht
     * @since 2025-12-06
     */
    ProductPageResult getNewProductsPaged(Integer page, Integer size,Long userId);

    /**
     * 查询用户的已下架商品（回收站）
     *
     * @param userId 用户ID
     * @param searchWords 搜索关键词
     * @return 已下架商品列表
     * @author ysg - 资深架构师
     * @since 2025-11-28
     */
    List<Product> getUnpublishedProducts(Long userId, String searchWords, Integer page, Integer size);

    /**
     * 刷新商品排名（更新商品的update_time）
     *
     * @param id 商品ID
     * @param userId 用户ID
     * @return 是否成功
     * @author ysg - 资深架构师
     * @since 2025-11-28
     */
    boolean refreshProduct(Long id, Long userId);

    /**
     * 刷新商品排名（支持刷新至指定位置），按"更新时间排序"口径（只动 update_time）。
     *
     * @param id              商品ID
     * @param userId          用户ID
     * @param targetProductId 目标商品ID（为空时按常规刷新，update_time = now）
     * @param position        相对目标商品的位置：before=其前面 / after=其后面
     * @return 是否成功
     * @author bugfix_wpq
     * @since 2026-10-23
     */
    boolean refreshProduct(Long id, Long userId, Long targetProductId, String position);

    /**
     * 刷新商品排名（支持刷新至指定位置），可按排序口径区分落点字段。
     *
     * <p>sortType=created（按发布时间排序）口径：<b>位置由 create_time 决定</b>——
     * ① 常规刷新要求商品属于"今天"时间组（今天组即列表最前的组），把 create_time 重置为 now
     * （语义与"编辑=重新发布"一致），实现组内置顶；② 刷新至指定位置要求商品与目标商品同在
     * 今天时间组，把 create_time 设为目标 create_time 前/后 1 秒（钳制不跨出今天）。
     * 两种情况都同步把 update_time 刷为 now。</p>
     *
     * <p>sortType 为空或非 created：维持原有口径，只动 update_time、不限制时间组。</p>
     *
     * @param id              商品ID
     * @param userId          用户ID
     * @param targetProductId 目标商品ID（为空时按常规刷新）
     * @param position        相对目标商品的位置：before=其前面 / after=其后面
     * @param sortType        排序口径：created=按发布时间；空/updated=按更新时间（默认）
     * @return 是否成功
     */
    boolean refreshProduct(Long id, Long userId, Long targetProductId, String position, String sortType);
    
    /**
     * 根据分类查询商品列表
     *
     * @param categoryId 分类ID
     * @return 商品列表
     */
    List<Product> getProductsByCategory(Long categoryId);

    /**
     * 根据ID列表批量查询商品（解析 docId 关联的图片地址，填充 mainImage/imageList/detailList）
     *
     * @param ids 商品ID列表
     * @return 商品列表
     */
    List<Product> batchGetProductsByIds(List<Long> ids);

    /** 仅增强本人清理候选，保留已删除商品并返回店铺展示字段白名单。 */
    List<Map<String, Object>> enhanceCleanupProducts(List<Product> products, Long currentUserId);
    
    /**
     * 发布商品
     * 
     * @param id 商品ID
     * @param userId 用户ID
     * @return 是否成功
     */
    boolean publishProduct(Long id, Long userId);
    
    /**
     * 下架商品
     * 
     * @param id 商品ID
     * @param userId 用户ID
     * @return 是否成功
     */
    boolean unpublishProduct(Long id, Long userId);
    /**
     * 置顶商品
     *
     * @param id 商品ID
     * @param userId 用户ID
     * @return 是否成功
     */
    boolean pinProduct(Long id, Long userId);

    /**
     * 搜索商品
     * 
     * @param queryDTO 搜索条件
     * @return 搜索结果
     */
    PageResult<ProductSearchResultDTO> searchProducts(ProductSearchQueryDTO queryDTO, Long currentUserId);
    
    /**
     * 以图搜图
     * 
     * @param imageSearchDTO 图片搜索条件
     * @return 搜索结果
     */
    ProductImageSearchResultDTO searchProductsByImage(ProductImageSearchDTO imageSearchDTO);

    /**
     * 检查商品可用性
     *
     * @param productId 商品ID
     * @param quantity 数量
     * @return 是否可用
     */
    boolean checkProductAvailability(Long productId, Integer quantity);

    /**
     * 获取商品信息
     *
     * @param productId 商品ID
     * @return 商品信息
     */
    ProductInfoDTO getProductInfo(Long productId);

    /**
     * 获取商品规格信息
     *
     * @param productId 商品ID
     * @param productSpec 商品规格
     * @return 商品规格信息
     */
    ProductSpecRequest getProductSpecInfo(Long productId, String productSpec);

    /**
     * 批量获取商品信息
     *
     * @param productIds 商品ID列表
     * @return 商品信息列表
     */
    List<ProductInfoDTO> batchGetProductInfo(List<Long> productIds);

    /**
     * 获取商品实时价格
     *
     * @param productId 商品ID
     * @param quantity 数量
     * @return 实时价格
     */
    BigDecimal getProductRealTimePrice(Long productId, Integer quantity);

    /**
     * 检查商品是否参加促销活动
     *
     * @param productId 商品ID
     * @return 是否参加促销
     */
    boolean isProductOnPromotion(Long productId);

    /**
     * 获取商品促销信息
     *
     * @param productId 商品ID
     * @return 促销信息
     */
    ProductPromotionInfoDTO getProductPromotionInfo(Long productId);

    /**
     * 收藏/取消收藏商品
     * ✅ 新增方法: 支持切换收藏状态
     *
     * @param userId 用户ID
     * @param productId 商品ID
     * @return 是否成功
     * @author ysg
     * @since 2025-12-13
     */
    boolean toggleCollect(Long userId, Long productId);


    /**
     * 批量删除商品
     * ✅ 新增方法: 批量删除多个商品（逻辑删除）
     *
     * @param productIds 商品ID列表
     * @param userId 用户ID
     * @return 批量操作结果（成功数量、失败数量、失败的ID列表）
     * @author ysg - 资深架构师
     * @since 2025-12-15
     */
    java.util.Map<String, Object> batchDeleteProducts(List<Long> productIds, Long userId);

    /**
     * 批量发布商品
     * ✅ 新增方法: 批量发布多个商品（设置status=1）
     *
     * @param productIds 商品ID列表
     * @param userId 用户ID
     * @return 批量操作结果（成功数量、失败数量、失败的ID列表）
     * @author ysg - 资深架构师
     * @since 2025-12-15
     */
    java.util.Map<String, Object> batchPublishProducts(List<Long> productIds, Long userId);

    /**
     * 批量更新商品分类
     */
    java.util.Map<String, Object> batchUpdateCategory(List<Long> productIds, List<Map<String, Object>> categoryList, Long userId);

    Map<String, Object> batchUnpublishProducts(List<Long> productIds, Long userId);

    Map<String, Object> batchSetViewer(List<Long> productIds, String viewer, Long userId);

    boolean pushProductsForNew(Long userId, List<Long> productIds, Integer visibility, List<Long> customerIds);

    // 新增方法：获取我的推送列表
    List<ProductPushDTO> getMyPushList(Long userId, Integer page, Integer size);

    // 新增方法：获取关注好友的推送列表
    List<ProductPushDTO> getFollowingPushList(Long userId, Integer page, Integer size);

    PushStatusDTO getTodayPushStatus(Long userId);


    ProductPageResult getNewProducts(Long shopUserId, Long currentUserId, String keyword, Integer page, Integer size);

    ProductPageResult getNewProducts(Long shopUserId, Long currentUserId, String keyword,
                                     String startTime, String endTime,
                                     String sourceList, String categoryList,
                                     Integer page, Integer size);

    /**
     * 需求11.1-28：店铺上新商品列表 + 可选品牌筛选。
     *
     * <p>{@code brand} 非空时按「商品名包含品牌名」过滤（Mapper 里
     * {@code AND name LIKE CONCAT('%', #{brand}, '%')}，通配符已在 service 侧转义）；
     * 为 null / 空白时 SQL 与上面 9 参重载<b>完全一致</b>。</p>
     */
    ProductPageResult getNewProducts(Long shopUserId, Long currentUserId, String keyword,
                                     String startTime, String endTime,
                                     String sourceList, String categoryList,
                                     String brand,
                                     Integer page, Integer size);

    ProductPageResult getProductsByPrice(Long shopUserId, Long currentUserId, String keyword, Boolean ascending,
                                         Integer page, Integer size);

    ProductPageResult getProductsByPrice(Long shopUserId, Long currentUserId, String keyword, Boolean ascending,
                                         String startTime, String endTime,
                                         String sourceList, String categoryList,
                                         Integer page, Integer size);

    /**
     * 需求11.1-28：店铺商品列表（价格排序）+ 可选品牌筛选。语义同上。
     */
    ProductPageResult getProductsByPrice(Long shopUserId, Long currentUserId, String keyword, Boolean ascending,
                                         String startTime, String endTime,
                                         String sourceList, String categoryList,
                                         String brand,
                                         Integer page, Integer size);

    ProductPageResult getMyShopProductsByUserIdLite(Long shopUserId, Long currentUserId, String keyword,
                                                String startTime, String endTime,
                                                String sourceList, String categoryList,
                                                Integer page, Integer size);

    /**
     * 需求11.1-28：店铺商品列表（综合排序 Lite）+ 可选品牌筛选。语义同上。
     */
    ProductPageResult getMyShopProductsByUserIdLite(Long shopUserId, Long currentUserId, String keyword,
                                                String startTime, String endTime,
                                                String sourceList, String categoryList,
                                                String brand,
                                                Integer page, Integer size);
    ProductPageResult getMyShopProductsByUserId(Long shopUserId, Long currentUserId, String keyword,
                                                String startTime, String endTime,
                                                String sourceList, String categoryList,
                                                Integer page, Integer size);
    long countMyShopProductsByUserId(Long shopUserId, Long currentUserId, String keyword,
                                                String startTime, String endTime,
                                                String sourceList, String categoryList);

    /**
     * 查询商品
     *
     * @param page
     * @param size
     * @param userId
     * @return
     */
    ProductPageResult productListIndexAll(Integer page, Integer size, Long userId, Boolean lite);

    /**
     * 分享商品（创建用户动态，记录分享时间）
     *
     * @param userId    当前用户ID
     * @param productId 商品ID
     * @return 是否成功
     */
    boolean shareProduct(Long userId, Long productId);

    /**
     * 分享商品（带分享目标埋点）
     *
     * <p>分享目标用于统计“朋友圈分享次数 / 微信分享次数”等指标，
     * 取值 WECHAT/MOMENTS/QQ/QZONE/WEIBO；为空或非法时按 WECHAT 记录。</p>
     *
     * @param userId      当前用户ID
     * @param productId   商品ID
     * @param shareTarget 分享目标（可空）
     * @return 是否成功
     */
    boolean shareProduct(Long userId, Long productId, String shareTarget);
}
