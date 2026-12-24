package com.example.ht.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.product.entity.Product;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 商品Mapper接口
 * 
 * @author ht
 * @since 2024-01-01
 */
@Mapper
public interface ProductMapper extends BaseMapper<Product> {

    @Select("SELECT COUNT(*) FROM sys_product_viewer WHERE product_id=#{productId} AND user_id=#{userId}")
    int hasProductViewer(@Param("productId") Long productId, @Param("userId") Long userId);

    @Select("<script>SELECT product_id FROM sys_product_viewer WHERE user_id=#{userId} AND product_id IN " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    List<Long> selectAuthorizedProductIds(@Param("ids") List<Long> ids, @Param("userId") Long userId);

    @Select("SELECT user_id FROM sys_product_viewer WHERE product_id=#{productId} ORDER BY user_id")
    List<Long> selectProductViewerIds(@Param("productId") Long productId);

    @Select("SELECT v.user_id AS userId, u.nickname AS nickname, u.avatar_url AS avatarUrl " +
            "FROM sys_product_viewer v JOIN sys_user u ON u.id=v.user_id WHERE v.product_id=#{productId} AND u.deleted=0 ORDER BY v.user_id")
    List<java.util.Map<String,Object>> selectProductViewerUsers(@Param("productId") Long productId);

    @Select("<script>SELECT COUNT(*) FROM sys_user WHERE deleted=0 AND status=1 AND id IN " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    int countActiveViewerUsers(@Param("ids") List<Long> ids);

    @org.apache.ibatis.annotations.Delete("DELETE FROM sys_product_viewer WHERE product_id=#{productId}")
    int deleteProductViewers(@Param("productId") Long productId);

    @org.apache.ibatis.annotations.Insert("<script>INSERT INTO sys_product_viewer(product_id,user_id) VALUES " +
            "<foreach collection='ids' item='id' separator=','>(#{productId},#{id})</foreach></script>")
    int insertProductViewers(@Param("productId") Long productId, @Param("ids") List<Long> ids);

    @Update("UPDATE sys_product SET viewer='0', update_time=NOW() WHERE id=#{productId} AND create_user_id=#{userId} AND deleted=0")
    int makeProductPublic(@Param("productId") Long productId, @Param("userId") Long userId);

    /**
     * 清除同一用户下其他商品的置顶状态（将它们的 is_pinned 设为 0）
     *
     * @param userId     用户ID
     * @param currentId 当前被置顶的商品ID（排除此商品）
     * @return 受影响的行数
     */
    @Update("UPDATE sys_product SET is_pinned = 0 WHERE create_user_id = #{userId} AND id != #{currentId}")
    int clearPinStatusForOtherProducts(@Param("userId") Long userId, @Param("currentId") Long currentId);

    /**
     * 根据用户ID查询商品列表（综合排序）
     * 查询已发布的商品（status=1），按置顶优先、创建时间倒序排列
     *
     * @param userId 用户ID
     * @param searchWords 搜索关键词
     * @return 商品列表
     * @author ysg - 资深架构师
     * @since 2025-11-28
     */
    @Select("SELECT p.*, " +
            "u.nickname as user_nickname, " +
            "u.is_vip, " +
            "u.is_agent, " +
            "u.avatar_name " +
            "FROM sys_product p " +
            "LEFT JOIN sys_user u ON p.create_user_id = u.id " +
            "WHERE p.create_user_id = #{userId} AND p.deleted = 0 AND p.status = 1 " +
            "AND (p.name like concat('%', #{searchWords}, '%') or p.description like concat('%', #{searchWords}, '%') or " +
            "       p.barcode like concat('%', #{searchWords}, '%') or p.product_code like concat('%', #{searchWords}, '%')) " +
            "ORDER BY p.is_pinned DESC, p.update_time DESC, p.create_time DESC")
    List<Product> selectByUserId(@Param("userId") Long userId, @Param("searchWords") String searchWords);


    /**
     * 查询用户的已下架商品（回收站）
     *
     * @param userId 用户ID
     * @param searchWords 搜索关键词
     * @return 已下架商品列表
     * @author ysg - 资深架构师
     * @since 2025-11-28
     */
    @Select("<script>" +
            "SELECT p.*, " +
            "u.nickname as user_nickname, " +
            "u.avatar_name, " +
            "u.is_vip, " +
            "u.is_agent " +
            "FROM sys_product p " +
            "LEFT JOIN sys_user u ON p.create_user_id = u.id " +
            "WHERE p.create_user_id = #{userId} " +
            "AND p.deleted = 0 AND p.status = 2 " +
            "AND (p.name LIKE CONCAT('%', #{searchWords}, '%') " +
            "OR p.description LIKE CONCAT('%', #{searchWords}, '%') " +
            "OR p.barcode LIKE CONCAT('%', #{searchWords}, '%') " +
            "OR p.product_code LIKE CONCAT('%', #{searchWords}, '%')) " +
            "GROUP BY p.id " +
            "ORDER BY p.update_time DESC" +
            "<if test='offset != null and size != null'> LIMIT #{offset}, #{size}</if>" +
            "</script>")
    List<Product> selectUnpublishedByUserId(@Param("userId") Long userId,
                                            @Param("searchWords") String searchWords,
                                            @Param("offset") Integer offset,
                                            @Param("size") Integer size);
    /**
     * count
     * 查询关注用户的商品列表
     * 
     * @param userId
     * @param searchWords
     * @param sortType
     * @param priceAscending
     * @param start
     * @param end
     * @param source
     * @param category
     * @param createUserIdList
     * @return
     */
    long countFollowingProductsOptimized(
        @Param("userId") Long userId,
        @Param("searchWords") String searchWords,
        @Param("keywordTokens") Collection<String> keywordTokens,
        @Param("sortType") String sortType,
        @Param("priceAscending") Boolean priceAscending,
        @Param("start") String start,
        @Param("end") String end,
        @Param("source") String source,
        @Param("category") String category,
        @Param("createUserIdList") Collection<Long> createUserIdList
    );

     /**
      * 查询关注用户的商品列表
      *
      * @param userId
      * @param searchWords
      * @param sortType
      * @param priceAscending
      * @param start
      * @param end
      * @param source
      * @param category
      * @param createUserIdList
      * @return
      */
    List<String> selectFollowingProductIdsOptimized(
        @Param("page") Page<Product> page,
        @Param("userId") Long userId,
        @Param("searchWords") String searchWords,
        @Param("keywordTokens") Collection<String> keywordTokens,
        @Param("sortType") String sortType,
        @Param("priceAscending") Boolean priceAscending,
        @Param("start") String start,
        @Param("end") String end,
        @Param("source") String source,
        @Param("category") String category,
        @Param("createUserIdList") Collection<Long> createUserIdList
    );

    List<String> selectFollowingProductIdsRoundRobin(
        @Param("page") Page<Product> page,
        @Param("searchWords") String searchWords,
        @Param("keywordTokens") Collection<String> keywordTokens,
        @Param("start") String start,
        @Param("end") String end,
        @Param("source") String source,
        @Param("category") String category,
        @Param("createUserIdList") Collection<Long> createUserIdList
    );

    List<String> selectFollowingProductIdsBySingleUser(
        @Param("createUserId") Long createUserId,
        @Param("searchWords") String searchWords,
        @Param("keywordTokens") Collection<String> keywordTokens,
        @Param("start") String start,
        @Param("end") String end,
        @Param("source") String source,
        @Param("category") String category,
        @Param("limit") Integer limit
    );

    /**
     * count
     * 查询关注用户的商品列表
     *
     * @param userId 当前用户ID
     * @param searchWords 搜索关键词
     * @return 关注用户的商品列表
     * @author ysg - 资深架构师
     * @since 2024-01-01
     */
    long countFollowingProducts(@Param("userId") Long userId,
                                @Param("searchWords") String searchWords,
                                @Param("sortType") String sortType,
                                @Param("priceAscending") Boolean priceAscending,
                                @Param("start") String start,
                                @Param("end") String end,
                                @Param("source") String source,
                                @Param("category") String category);
    /**
     * 查询关注用户的商品列表
     *
     * @param userId 当前用户ID
     * @param searchWords 搜索关键词
     * @return 关注用户的商品列表
     * @author ysg - 资深架构师
     * @since 2024-01-01
     */
    Page<Product> selectFollowingProducts(@Param("page") Page<Product> page,
                                          @Param("userId") Long userId,
                                          @Param("searchWords") String searchWords,
                                          @Param("sortType") String sortType,
                                          @Param("priceAscending") Boolean priceAscending,
                                          @Param("start") String start,
                                          @Param("end") String end,
                                          @Param("source") String source,
                                          @Param("category") String category);

    /**
     * 查询关注用户的商品Id列表
     *
     * @param userId 当前用户ID
     * @param searchWords 搜索关键词
     * @return 关注用户的商品列表
     * @author ysg - 资深架构师
     * @since 2024-01-01
     */
    List<String> selectFollowingProductIds(@Param("page") Page<Product> page,
                                          @Param("userId") Long userId,
                                          @Param("searchWords") String searchWords,
                                          @Param("sortType") String sortType,
                                          @Param("priceAscending") Boolean priceAscending,
                                          @Param("start") String start,
                                          @Param("end") String end,
                                          @Param("source") String source,
                                          @Param("category") String category);
    /**
     * 查询关注用户的商品 按Id列表
     */
    List<Product> selectFollowingProductsByIds(
        @Param("ids") List<String> ids,
        @Param("sortType") String sortType,
        @Param("priceAscending") Boolean priceAscending,
        @Param("userId") Long userId
    );
    
    /**
     * 根据分类查询商品列表
     * 
     * @param categoryId 分类ID
     * @return 商品列表
     */
    @Select("SELECT * FROM sys_product WHERE FIND_IN_SET(#{categoryId}, category_ids) > 0 AND deleted = 0 AND status = 1 ORDER BY create_time DESC")
    List<Product> selectByCategory(@Param("categoryId") Long categoryId);
    
    /**
     * 根据状态查询商品列表
     *
     * @param status 商品状态
     * @return 商品列表
     */
    @Select("SELECT * FROM sys_product WHERE status = #{status} AND deleted = 0 ORDER BY create_time DESC")
    List<Product> selectByStatus(@Param("status") Integer status);

    /**
     * 原子扣减库存
     * 使用数据库级别的原子操作，防止并发超卖
     *
     * @param productId 商品ID
     * @param quantity 扣减数量
     * @return 影响行数，0表示库存不足或商品不存在
     */
    @Update("UPDATE sys_product SET inventory = inventory - #{quantity}, update_time = NOW() " +
            "WHERE id = #{productId} AND inventory >= #{quantity} AND status = 1 AND deleted = 0")
    int deductInventory(@Param("productId") Long productId, @Param("quantity") Integer quantity);

    /**
     * 回滚库存（订单取消时使用）
     *
     * @param productId 商品ID
     * @param quantity 回滚数量
     * @return 影响行数
     */
    @Update("UPDATE sys_product SET inventory = inventory + #{quantity}, update_time = NOW() " +
            "WHERE id = #{productId} AND deleted = 0")
    int rollbackInventory(@Param("productId") Long productId, @Param("quantity") Integer quantity);

    // 清理过期推送
    @Update("UPDATE sys_product SET push_status = 2 WHERE push_status = 1 AND push_expire_time <= #{now}")
    int cleanExpiredPushes(@Param("now") LocalDateTime now);


    List<Product> selectMyShopProductByUserIdWithPageLite(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Long> selectMyShopProductIdsByUserIdWithPageLite(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("brand") String brand,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Long> selectMyShopProductIdsByUserIdWithPageLiteFastKeyword(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("brand") String brand,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Product> selectMyShopProductByUserIdWithPageLiteDescriptionFallback(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Long> selectMyShopProductIdsByUserIdWithPageLiteDescriptionFallback(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("brand") String brand,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Product> selectMyShopProductByUserIdWithPage(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Product> selectMyShopProductByUserIdWithPage2(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Long> selectMyShopProductIdsByUserIdWithPage2(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    /**
     * 查询店铺普通商品ID（排除置顶商品），带分页。
     * 置顶商品由 /product/user/{id}/pinned 单独分页下发，避免挤占普通区分页坑位。
     */
    List<Long> selectMyShopProductIdsExcludePinned(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Long> selectMyShopProductIdsByUserIdWithPage2FastKeyword(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Product> selectMyShopProductByUserIdWithPage2DescriptionFallback(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Long> selectMyShopProductIdsByUserIdWithPage2DescriptionFallback(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Product> selectProductByCategoryAndUserId(
            @Param("userId") Long userId,
            @Param("category") String category);

    List<Product> selectProductPageByCategoryAndUserId(
            @Param("userId") Long userId,
            @Param("category") String category,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Product> selectProductPageByCategoryAndUserIdLiteKeyword(
            @Param("userId") Long userId,
            @Param("category") String category,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Product> selectProductPageByCategoryAndUserIdDescriptionKeyword(
            @Param("userId") Long userId,
            @Param("category") String category,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    Long countProductByCategoryAndUserIdLiteKeyword(
            @Param("userId") Long userId,
            @Param("category") String category,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens);

    Long countProductByCategoryAndUserId(
            @Param("userId") Long userId,
            @Param("category") String category,
            @Param("keyword") String keyword);

    List<Long> selectProductIdsByCategoryAndUserId(
            @Param("userId") Long userId,
            @Param("category") String category);

    List<Product> selectBoundProductsByCategoryAndUserId(
            @Param("userId") Long userId,
            @Param("category") String category);

    Long countMyShopProductByUserId(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category);

    Long countMyShopProductByUserIdDescriptionFallback(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category);

    List<Product> selectNewProductsWithPage(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Long> selectNewProductIdsWithPage(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("brand") String brand,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Long> selectNewProductIdsWithPageFastKeyword(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("brand") String brand,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Product> selectNewProductsWithPageDescriptionFallback(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Long> selectNewProductIdsWithPageDescriptionFallback(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("brand") String brand,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    Long countNewProducts(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("start") String start,
            @Param("end") String end);

    List<Product> selectByUserIdWithPriceSortPage(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("ascending") Boolean ascending,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Long> selectPriceSortedProductIdsWithPage(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("ascending") Boolean ascending,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("brand") String brand,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Long> selectPriceSortedProductIdsWithPageFastKeyword(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("ascending") Boolean ascending,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("brand") String brand,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Product> selectByUserIdWithPriceSortPageDescriptionFallback(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("ascending") Boolean ascending,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Long> selectPriceSortedProductIdsWithPageDescriptionFallback(
            @Param("userId") Long userId,
            @Param("keyword") String keyword,
            @Param("keywordTokens") Collection<String> keywordTokens,
            @Param("ascending") Boolean ascending,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("source") String source,
            @Param("category") String category,
            @Param("brand") String brand,
            @Param("offset") Integer offset,
            @Param("size") Integer size);

    List<Product> selectProductListByIds(@Param("ids") Collection<Long> ids);

    List<Product> selectProductLiteByIds(@Param("ids") Collection<Long> ids);

    Long countByUserIdWithPriceSort(
            @Param("userId") Long userId,
            @Param("keyword") String keyword);


    /**
     * 查询关注用户的商品列表
     *
     * @param userId 当前用户ID
     * @param searchWords 搜索关键词
     * @return 关注用户的商品列表
     * @author ysg - 资深架构师
     * @since 2024-01-01
     */
    Page<Product> selectFollowingProductsWithSelf(@Param("page") Page<Product> page,
                                          @Param("userId") Long userId,
                                          @Param("searchWords") String searchWords,
                                          @Param("sortType") String sortType,
                                          @Param("priceAscending") Boolean priceAscending,
                                          @Param("start") String start,
                                          @Param("end") String end,
                                          @Param("source") String source,
                                          @Param("category") String category);

    /**
     * 查询 用户待同步新上架商品
     *
     * @param ruleId
     * @param sourceShopId
     * @return startTime
     */
    List<Product> selectNewProductSync(
        @Param("ruleId") Long ruleId,
        @Param("sourceShopId") Long sourceShopId,
        @Param("startTime") LocalDateTime startTime,
        @Param("limit") int limit
    );


    /**
     * 批量管理查询 product id
     *
     * @param userId
     * @param keyword
     * @param start
     * @param end
     * @param source
     * @param category
     * @param limitNum
     * @return
     */
    List<String> selectProductIdByUserIdForBatchManage(
        @Param("userId") Long userId,
        @Param("keyword") String keyword,
        @Param("start") String start,
        @Param("end") String end,
        @Param("source") String source,
        @Param("category") String category,
        @Param("limitNum") Integer limitNum);

    /**
     * 批量更新商品删除状态
     * 
     * @param ids
     * @param createUserId
     * @param deleted
     * @return
     */
    int batchUpdateDeletedByIdsAndCreateUserId(
        @Param("ids") Collection<Long> ids,
        @Param("createUserId") Long createUserId,
        @Param("deleted") int deleted,
        @Param("updateTime") LocalDateTime updateTime);

    /**
     * 查询商品
     * 关联文档未索引的
     * 
     * @param ids
     * @return
     */    
    List<Product> selectDocNonIndexedByIds(
        @Param("ids") Collection<Long> ids
    );

    /**
     * 批量更新商品分类
     * 
     * @param ids
     * @param categoryList
     * @param createUserId
     * @param updateTime
     * @return
     */
    int batchUpdateCategoryListByIdsAndCreateUserId(
        @Param("ids") Collection<Long> ids,
        @Param("categoryList") String categoryList,
        @Param("createUserId") Long createUserId,
        @Param("updateTime") LocalDateTime updateTime
    );

    /**
     * 批量设置可见性
     * 
     * @param ids
     * @param viewer
     * @param createUserId
     * @param updateTime
     * @return
     */
    int batchUpdateViewerByIdsAndCreateUserId(
        @Param("ids") Collection<Long> ids,
        @Param("viewer") String viewer,
        @Param("createUserId") Long createUserId,
        @Param("updateTime") LocalDateTime updateTime
    );

    /**
     * 批量下架商品
     * 
     * @param ids
     * @param createUserId
     * @param deleted
     * @return
     */
    int batchUnpublishByIdsAndCreateUserId(
        @Param("ids") Collection<Long> ids,
        @Param("createUserId") Long createUserId,
        @Param("status") int status,
        @Param("updateTime") LocalDateTime updateTime
    );

    /**
     * 查询关注用户的商品列表
     * 
     * @param createUserIdList
     * @return
     */
    List<String> selectProductIdsByCreateUserIdList (
        @Param("page") Page<Product> page,
        @Param("createUserIdList") Collection<Long> createUserIdList
    );

    /**
     * 查询商品 按Id列表
     */
    List<Product> selectProductsByIds(
        @Param("ids") List<String> ids
    );

    /**
     * 统计剩余商品数量（包含已删除商品，绕过 @TableLogic 逻辑删除过滤）
     * 用于 ES 全量同步，需将已删除商品也同步到 ES（ES 查询侧通过 deleted 字段过滤）
     *
     * @param lastId 上次同步的最后商品ID，为 null 时从全表统计
     * @return 剩余商品数量
     */
    @Select("SELECT COUNT(*) FROM sys_product WHERE id > COALESCE(#{lastId}, 0)")
    long countAllIncludeDeleted(@Param("lastId") Long lastId);

    /**
     * 按ID升序分页查询商品（包含已删除商品，绕过 @TableLogic 逻辑删除过滤）
     * 用于 ES 全量同步，需将已删除商品也同步到 ES（ES 查询侧通过 deleted 字段过滤）
     *
     * <p>只取 ES 文档需要的 31 列，不读 {@code detail_list} / {@code spec_list} /
     * {@code spec_detail_list} / {@code remark} 等大字段 —— 下游不使用，且会触发 InnoDB
     * 行外溢出页读取。新增 ES 字段时须同步补列，由 {@code ProductMapperEsSyncColumnsTest} 守护。</p>
     *
     * @param lastId 上次同步的最后商品ID，为 null 时从第一条开始
     * @param limit  每批查询条数
     * @return 商品列表
     */
    @Select("SELECT id, create_user_id, name, description, main_image, image_list, " +
            "main_image_doc_id, image_doc_ids, detail_doc_ids, " +
            "category_list, category_id, category_ids, source_list, source_type, " +
            "price, price_num, barcode, product_code, product_old_id, " +
            "inventory, weight, status, is_pinned, " +
            "create_time, rela_create_time, update_time, last_view_time, " +
            "deleted, push_status, push_time, push_expire_time " +
            "FROM sys_product WHERE id > COALESCE(#{lastId}, 0) ORDER BY id ASC LIMIT #{limit}")
    List<Product> selectAllIncludeDeleted(@Param("lastId") Long lastId, @Param("limit") int limit);

    /**
     * 按 ID 升序分页查询商品（含已删除，绕过 @TableLogic），带 ID 上限。
     * 用于并行全量同步的分段扫描：每段只扫 {@code (lastId, maxId]} 区间，互不重叠。
     *
     * <p>列集合与 {@link #selectAllIncludeDeleted} 完全一致（由 {@code ProductMapperEsSyncColumnsTest} 守护）。</p>
     *
     * @param lastId 上次同步的最后商品ID（不含），为 null 时从第一条开始
     * @param maxId  本段 ID 上限（含）；为 null 表示无上限（兜底捕获续跑期间新插入的商品）
     * @param limit  每批查询条数
     * @return 商品列表
     */
    @Select("<script>SELECT id, create_user_id, name, description, main_image, image_list, " +
            "main_image_doc_id, image_doc_ids, detail_doc_ids, " +
            "category_list, category_id, category_ids, source_list, source_type, " +
            "price, price_num, barcode, product_code, product_old_id, " +
            "inventory, weight, status, is_pinned, " +
            "create_time, rela_create_time, update_time, last_view_time, " +
            "deleted, push_status, push_time, push_expire_time " +
            "FROM sys_product WHERE id &gt; COALESCE(#{lastId}, 0) " +
            "<if test='maxId != null'>AND id &lt;= #{maxId} </if>" +
            "ORDER BY id ASC LIMIT #{limit}</script>")
    List<Product> selectAllIncludeDeletedRange(@Param("lastId") Long lastId,
                                              @Param("maxId") Long maxId,
                                              @Param("limit") int limit);

    /**
     * 统计剩余商品数量（含已删除，绕过 @TableLogic），带 ID 上限。
     * 用于并行全量同步进度分母：各段 {@code (lastId, maxId]} 计数互不重叠、可加。
     *
     * @param lastId 上次同步的最后商品ID（不含），为 null 时从第一条开始
     * @param maxId  本段 ID 上限（含）；为 null 表示无上限
     * @return 剩余商品数量
     */
    @Select("<script>SELECT COUNT(*) FROM sys_product WHERE id &gt; COALESCE(#{lastId}, 0) " +
            "<if test='maxId != null'>AND id &lt;= #{maxId} </if></script>")
    long countAllIncludeDeletedRange(@Param("lastId") Long lastId, @Param("maxId") Long maxId);

    // ==================== ES 采集兜底巡检：MySQL 侧水位 ====================

    /**
     * 商品表主键水位（兜底巡检用）。
     *
     * <p>走 {@code PRIMARY KEY (id)}：MySQL 取索引 B+ 树最右节点即可，<b>O(1)，零风险</b>。
     * 与 ES {@code products} 索引的 {@code max(id)} 聚合比对，即可判断 Canal 同步是否停摆
     * （binlog 被清理导致漏事件时的间接信号）。</p>
     *
     * <p><b>注意</b>：与 {@code countAllIncludeDeleted} 不同，本方法<b>不做 COUNT</b>——
     * 769 万行的 {@code COUNT(*)} 需要扫索引，不适合每 60s 高频调用。</p>
     *
     * @return 全表最大 id；空表返回 {@code null}
     */
    @Select("SELECT MAX(id) FROM sys_product")
    Long selectMaxId();

    /**
     * 商品表更新时间水位（兜底巡检用，<b>可选增强，默认不调用</b>）。
     *
     * <p><b>⚠️ 性能前提（务必阅读）</b>：{@code sys_product} 目前<b>没有以 {@code update_time} 打头的索引</b>
     * （现有的 {@code idx_product_stats_update_time} 以 {@code create_user_id} 打头，不满足
     * {@code MAX(update_time)} 的索引优化条件），因此执行本条 SQL 会 <b>全表扫描 769 万行</b>。</p>
     *
     * <p>调用方必须由 {@code CanalEsFallbackTask#UPDATE_TIME_WATERMARK_ENABLED} 开关控制，
     * 且该开关只能在 {@code db/migration/V20260919__sys_product_update_time_index.sql}
     * 中的索引建成后才可置为 true。</p>
     *
     * @return 全表最大 update_time；空表返回 {@code null}
     */
    @Select("SELECT MAX(update_time) FROM sys_product")
    LocalDateTime selectMaxUpdateTime();

    /**
     * 探测 {@code idx_product_update_time} 索引是否已建（返回 0 表示未建）。
     *
     * <p>供「ES 采集兜底巡检」在启用「商品更新时间水位」前做安全校验：
     * 若该索引不存在，{@code MAX(update_time)} 会退化为全表扫描 769 万行 / 17.8GB，
     * 每 60s 执行一次足以打爆数据库。查询 {@code information_schema} 是内存表操作，代价极小。</p>
     *
     * @return 匹配的索引列数；>0 表示索引已就绪
     */
    @Select("SELECT COUNT(*) FROM information_schema.statistics "
            + "WHERE table_schema = DATABASE() AND table_name = 'sys_product' "
            + "AND index_name = 'idx_product_update_time'")
    int countUpdateTimeIndex();
}
