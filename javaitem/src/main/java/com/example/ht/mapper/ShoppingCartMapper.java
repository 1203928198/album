//package com.example.ht.mapper;
//
//import com.baomidou.mybatisplus.core.mapper.BaseMapper;
//import com.example.ht.product.entity.ShoppingCart;
//import org.apache.ibatis.annotations.Mapper;
//import org.apache.ibatis.annotations.Param;
//
//import java.util.List;
//
///**
// * 购物车Mapper接口
// *
// * @author ht
// * @since 2024-01-01
// */
//@Mapper
//public interface ShoppingCartMapper extends BaseMapper<ShoppingCart> {
//
//    /**
//     * 根据用户ID获取购物车列表
//     *
//     * @param userId 用户ID
//     * @return 购物车列表
//     */
//    List<ShoppingCart> selectByUserId(@Param("userId") Long userId);
//
//    /**
//     * 根据用户ID和商品ID查找购物车项
//     *
//     * @param userId 用户ID
//     * @param productId 商品ID
//     * @param productSpec 商品规格
//     * @return 购物车项
//     */
//    ShoppingCart selectByUserAndProduct(@Param("userId") Long userId,
//                                       @Param("productId") Long productId,
//                                       @Param("productSpec") String productSpec);
//
//    /**
//     * 清空用户购物车
//     *
//     * @param userId 用户ID
//     * @return 影响行数
//     */
//    int deleteByUserId(@Param("userId") Long userId);
//}