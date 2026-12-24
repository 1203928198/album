package com.example.ht.product.mapper;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.product.entity.ProductSourceUser;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * 商品来源用户ID映射Mapper（供应商追溯新增数据源）
 * 对应表：sys_product_source_user
 *
 * @author ht
 * @since 2026-08-18
 */
@Mapper
public interface ProductSourceUserMapper extends BaseMapper<ProductSourceUser> {

    /**
     * 查询用户名下商品的供应商（来源用户）映射 JSON 列表（已去重）
     * source_user_id 为 JSON 数组字符串（示例：[{"id":"1171","nickname":"小然123"}]），
     * 由调用方解析提取 id；直接使用冗余字段 user_id 过滤，无需 JOIN sys_product
     *
     * @param userId 用户ID
     * @return 来源用户 JSON 列表（已去重）
     */
    @Select("SELECT DISTINCT source_user_id " +
            "FROM sys_product_source_user " +
            "WHERE user_id = #{userId} " +
            "AND source_user_id IS NOT NULL " +
            "AND source_user_id != ''")
    List<String> selectSourceUserJsonsByUserId(@Param("userId") Long userId);

    /**
     * 查询用户名下商品的供应商（来源用户）ID列表（已去重）
     * 解析 source_user_id JSON 数组字符串（示例：[{"id":"1171","nickname":"小然123"}]），
     * 兼容旧数据（纯数字ID字符串）
     *
     * @param userId 用户ID
     * @return 供应商ID列表（已去重）
     */
    default List<Long> selectSupplierIdsByUserId(Long userId) {
        return selectSourceUserJsonsByUserId(userId).stream()
                .flatMap(ProductSourceUserMapper::parseSourceUserIds)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * 批量 Upsert 商品来源用户映射
     * 依赖唯一索引 uk_product_id(product_id) 实现 INSERT ... ON DUPLICATE KEY UPDATE
     *
     * @param list 映射列表
     * @return 影响行数
     */
    @Insert("<script> " +
            "INSERT INTO sys_product_source_user (product_id, user_id, source_user_id) " +
            "VALUES " +
            "<foreach collection='list' item='item' separator=','> " +
            "  (#{item.productId}, #{item.userId}, #{item.sourceUserId}) " +
            "</foreach> " +
            "ON DUPLICATE KEY UPDATE " +
            "  user_id = VALUES(user_id), " +
            "  source_user_id = VALUES(source_user_id) " +
            "</script>")
    int batchUpsert(@Param("list") List<ProductSourceUser> list);

    /**
     * 解析来源用户映射 JSON（source_user_id 存储 JSON 数组字符串），
     * 兼容旧数据（纯数字ID字符串）
     *
     * @param sourceUserJson 来源用户 JSON 字符串
     * @return 来源用户ID流
     */
    static Stream<Long> parseSourceUserIds(String sourceUserJson) {
        if (sourceUserJson == null || sourceUserJson.trim().isEmpty()) {
            return Stream.empty();
        }
        String text = sourceUserJson.trim();
        // 兼容旧数据：纯数字ID
        if (text.chars().allMatch(Character::isDigit)) {
            try {
                return Stream.of(Long.valueOf(text));
            } catch (NumberFormatException e) {
                return Stream.empty();
            }
        }
        try {
            JSONArray array = JSONUtil.parseArray(text);
            return IntStream.range(0, array.size())
                    .mapToObj(i -> {
                        try {
                            JSONObject obj = array.getJSONObject(i);
                            return Long.valueOf(obj.getStr("id"));
                        } catch (Exception e) {
                            return null;
                        }
                    })
                    .filter(Objects::nonNull);
        } catch (Exception e) {
            return Stream.empty();
        }
    }

    /**
     * 删除指定商品的来源用户映射
     *
     * @param productId 商品ID
     * @return 影响行数
     */
    @Delete("DELETE FROM sys_product_source_user WHERE product_id = #{productId}")
    int deleteByProductId(@Param("productId") Long productId);
}
