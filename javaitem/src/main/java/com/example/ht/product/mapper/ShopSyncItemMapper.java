package com.example.ht.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.dto.AdminSyncItemVO;
import com.example.ht.product.entity.ShopSyncItem;
import org.apache.ibatis.annotations.*;

@Mapper
public interface ShopSyncItemMapper extends BaseMapper<ShopSyncItem> {

    @Select("<script>SELECT i.id, i.rule_id, i.source_shop_id, i.target_shop_id, " +
            "i.event_key, i.source_version, i.target_product_id, i.source_product_id, i.sync_type, i.sync_log_id, i.product_name, i.description, " +
            "i.main_image, i.main_image_doc_id, i.create_time, i.process_time, " +
            "i.status, i.complete_time, i.error_msg, " +
            "a.nickname AS source_shop_name, b.nickname AS target_shop_name, " +
            "a.avatar_url AS source_shop_avatar_url, b.avatar_url AS target_shop_avatar_url, " +
            "a.avatar_doc_id AS source_avatar_doc_id, b.avatar_doc_id AS target_avatar_doc_id " +
            "FROM shop_sync_item i LEFT JOIN sys_user a ON a.id=i.source_shop_id " +
            "LEFT JOIN sys_user b ON b.id=i.target_shop_id " +
            "<where>" +
            "<if test='shopA != null'>AND (CONCAT('',i.source_shop_id)=#{shopA} OR a.nickname LIKE CONCAT('%',#{shopA},'%'))</if> " +
            "<if test='shopB != null'>AND (CONCAT('',i.target_shop_id)=#{shopB} OR b.nickname LIKE CONCAT('%',#{shopB},'%'))</if> " +
            "<if test='status != null'>AND i.status=#{status}</if> " +
            "<if test='ruleId != null'>AND i.rule_id=#{ruleId}</if> " +
            "<if test='description != null'>AND i.description LIKE CONCAT('%',#{description},'%')</if> " +
            "</where> ORDER BY i.create_time DESC, i.id DESC</script>")
    Page<AdminSyncItemVO> selectItems(Page<AdminSyncItemVO> page, @Param("shopA") String shopA, @Param("shopB") String shopB,
                                     @Param("ruleId") Long ruleId, @Param("status") Integer status, @Param("description") String description);
    @Select("SELECT COALESCE(SUM(status IN (0,1)),0) AS pendingSyncCount, COALESCE(SUM(status=2),0) AS successSyncCount, COALESCE(SUM(status=3),0) AS failedSyncCount FROM shop_sync_item")
    java.util.Map<String,Object> selectGlobalTotals();
    @Select("SELECT COALESCE(SUM(status IN (0,1)),0) AS pendingSyncCount, COALESCE(SUM(status=2),0) AS successSyncCount, COALESCE(SUM(status=3),0) AS failedSyncCount FROM shop_sync_item WHERE rule_id=#{ruleId}")
    java.util.Map<String,Object> selectRuleTotals(@Param("ruleId") Long ruleId);
    @Select("<script>SELECT rule_id AS ruleId, SUM(status IN (0,1)) AS pendingSyncCount, SUM(status=2) AS successSyncCount, SUM(status=3) AS failedSyncCount FROM shop_sync_item WHERE rule_id IN <foreach collection='ruleIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> GROUP BY rule_id</script>")
    java.util.List<java.util.Map<String,Object>> selectRulesTotals(@Param("ruleIds") java.util.List<Long> ruleIds);
}
