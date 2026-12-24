package com.example.ht.product.mapper;

import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ShoppingCart;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 悲观锁购物车Mapper接口
 * 提供使用悲观锁的数据库操作
 */
@Mapper
public interface PessimisticLockCartMapper {

    /**
     * 使用悲观锁查询商品信息
     * FOR UPDATE 会锁定选中的行，防止其他事务修改这些行直到当前事务提交
     */
    @Select("SELECT * FROM product WHERE id = #{productId} FOR UPDATE")
    Product selectProductForUpdate(@Param("productId") Long productId);

    /**
     * 使用悲观锁查询购物车项
     * 根据用户ID、产品ID和规格锁定对应的购物车记录
     */
    @Select("SELECT * FROM shopping_cart WHERE user_id = #{userId} AND product_id = #{productId} AND product_spec = #{productSpec} FOR UPDATE")
    ShoppingCart selectCartForUpdate(
            @Param("userId") Long userId,
            @Param("productId") Long productId,
            @Param("productSpec") String productSpec);

    /**
     * 使用悲观锁查询购物车项By ID
     * 根据购物车项ID锁定对应的记录
     */
    @Select("SELECT * FROM shopping_cart WHERE id = #{cartItemId} FOR UPDATE")
    ShoppingCart selectCartByIdForUpdate(@Param("cartItemId") Long cartItemId);

    /**
     * 批量使用悲观锁查询商品信息
     * IN 子句用于传入多个产品ID，并为每个选中的商品加锁
     */
    @Select({"<script>",
            "SELECT * FROM product WHERE id IN",
            "<foreach item='id' collection='productIds' open='(' separator=',' close=')'>",
            "#{id}",
            "</foreach> FOR UPDATE",
            "</script>"})
    List<Product> selectProductsForUpdate(@Param("productIds") List<Long> productIds);

    /**
     * 使用乐观锁更新购物车数量
     * version 字段用于实现乐观锁控制，确保只有在版本号匹配时才执行更新
     */
    @Update({"<script>",
            "UPDATE shopping_cart SET quantity = #{quantity}, update_time = #{updateTime}" +
                    " WHERE id = #{cartItemId} AND update_time = #{originalUpdateTime}",
            "</script>"})
    int updateCartWithOptimisticLock(
            @Param("cartItemId") Long cartItemId,
            @Param("quantity") Integer quantity,
            @Param("updateTime") LocalDateTime updateTime,
            @Param("originalUpdateTime") LocalDateTime originalUpdateTime);

    /**
     * 批量新增购物车项
     */
    @Insert({"<script>",
            "INSERT INTO shopping_cart (user_id, product_id, product_spec, quantity, selected, create_time, update_time) VALUES ",
            "<foreach item='item' collection='list' separator=','>",
            "(#{item.userId}, #{item.productId}, #{item.productSpec}, #{item.quantity}, #{item.selected}, #{item.createTime}, #{item.updateTime})",
            "</foreach>",
            "</script>"})
    int batchInsertCarts(@Param("list") List<ShoppingCart> list);
}
