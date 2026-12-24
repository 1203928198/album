package com.example.ht.productsync.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.productsync.entity.ProductSyncRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface ProductSyncRecordMapper extends BaseMapper<ProductSyncRecord> {

    /**
     * 按同步状态统计（serviceId 为 null 时统计全部）
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM product_sync_record " +
            "WHERE sync_status = #{status} " +
            "<if test='serviceId != null'> AND service_id = #{serviceId} </if>" +
            "<if test='start != null'> AND sync_time &gt;= #{start} </if>" +
            "<if test='end != null'> AND sync_time &lt;= #{end} </if>" +
            "</script>")
    long countByStatus(@Param("serviceId") Long serviceId,
                       @Param("status") String status,
                       @Param("start") LocalDateTime start,
                       @Param("end") LocalDateTime end);

    /**
     * 按同步类型统计
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM product_sync_record " +
            "WHERE sync_type = #{type} " +
            "<if test='serviceId != null'> AND service_id = #{serviceId} </if>" +
            "<if test='start != null'> AND sync_time &gt;= #{start} </if>" +
            "<if test='end != null'> AND sync_time &lt;= #{end} </if>" +
            "</script>")
    long countByType(@Param("serviceId") Long serviceId,
                     @Param("type") String type,
                     @Param("start") LocalDateTime start,
                     @Param("end") LocalDateTime end);

    /**
     * 最大记录ID（作为水位）
     */
    @Select("<script>" +
            "SELECT MAX(id) FROM product_sync_record " +
            "WHERE 1=1 " +
            "<if test='serviceId != null'> AND service_id = #{serviceId} </if>" +
            "<if test='start != null'> AND sync_time &gt;= #{start} </if>" +
            "<if test='end != null'> AND sync_time &lt;= #{end} </if>" +
            "</script>")
    Long maxId(@Param("serviceId") Long serviceId,
               @Param("start") LocalDateTime start,
               @Param("end") LocalDateTime end);

    /**
     * 最大同步时间
     */
    @Select("<script>" +
            "SELECT MAX(sync_time) FROM product_sync_record " +
            "WHERE 1=1 " +
            "<if test='serviceId != null'> AND service_id = #{serviceId} </if>" +
            "<if test='start != null'> AND sync_time &gt;= #{start} </if>" +
            "<if test='end != null'> AND sync_time &lt;= #{end} </if>" +
            "</script>")
    LocalDateTime maxSyncTime(@Param("serviceId") Long serviceId,
                              @Param("start") LocalDateTime start,
                              @Param("end") LocalDateTime end);

    /**
     * 最大更新时间
     */
    @Select("<script>" +
            "SELECT MAX(update_time) FROM product_sync_record " +
            "WHERE 1=1 " +
            "<if test='serviceId != null'> AND service_id = #{serviceId} </if>" +
            "<if test='start != null'> AND sync_time &gt;= #{start} </if>" +
            "<if test='end != null'> AND sync_time &lt;= #{end} </if>" +
            "</script>")
    LocalDateTime maxUpdateTime(@Param("serviceId") Long serviceId,
                                @Param("start") LocalDateTime start,
                                @Param("end") LocalDateTime end);

    @Select("<script>" +
            "SELECT p.category_id AS categoryId, COUNT(*) AS cnt " +
            "FROM product_sync_record r " +
            "LEFT JOIN sys_product p ON r.product_id = p.id " +
            "WHERE 1=1 " +
            "<if test='serviceId != null'> AND r.service_id = #{serviceId} </if>" +
            "<if test='start != null'> AND r.sync_time &gt;= #{start} </if>" +
            "<if test='end != null'> AND r.sync_time &lt;= #{end} </if>" +
            "GROUP BY p.category_id " +
            "ORDER BY cnt DESC " +
            "LIMIT 20" +
            "</script>")
    List<Map<String, Object>> countByCategory(@Param("serviceId") Long serviceId,
                                              @Param("start") LocalDateTime start,
                                              @Param("end") LocalDateTime end);

    @Select("<script>" +
            "SELECT p.category_id AS categoryId, r.sync_status AS status, COUNT(*) AS cnt " +
            "FROM product_sync_record r " +
            "LEFT JOIN sys_product p ON r.product_id = p.id " +
            "WHERE 1=1 " +
            "<if test='serviceId != null'> AND r.service_id = #{serviceId} </if>" +
            "<if test='start != null'> AND r.sync_time &gt;= #{start} </if>" +
            "<if test='end != null'> AND r.sync_time &lt;= #{end} </if>" +
            "GROUP BY p.category_id, r.sync_status" +
            "</script>")
    List<Map<String, Object>> countByCategoryAndStatus(@Param("serviceId") Long serviceId,
                                                       @Param("start") LocalDateTime start,
                                                       @Param("end") LocalDateTime end);
}