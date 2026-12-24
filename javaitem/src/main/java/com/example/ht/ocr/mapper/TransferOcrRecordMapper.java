package com.example.ht.ocr.mapper;

import org.apache.ibatis.annotations.MapKey;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface TransferOcrRecordMapper {

    /* 图片维度统计暂时停用，保留查询代码。
    @Select("SELECT COUNT(*) AS imageCallCount, " +
            "COUNT(CASE WHEN ocr_status='recognized' THEN 1 END) AS imageRecognized, " +
            "COUNT(CASE WHEN ocr_status='failed' THEN 1 END) AS imageFailed " +
            "FROM ocr_record FORCE INDEX (idx_ocr_record_stats_filter) WHERE product_type IN ('auto_transfer','batch_transfer','single_transfer') " +
            "AND ocr_type='image_contact_mask' AND source_image_url IS NOT NULL")
    Map<String, Object> imageRecognitionCalls();
    */

    // 所有任务概览指标在同一次扫描中聚合；类型指标仍只统计待识别任务。
    @Select("SELECT " +
            "COUNT(*) AS taskCount, " +
            "COUNT(CASE WHEN ocr_status = 'pending' OR ocr_status IS NULL THEN 1 END) AS pending, " +
            "COUNT(CASE WHEN ocr_status = 'recognized' THEN 1 END) AS recognized, " +
            "COUNT(CASE WHEN ocr_status = 'failed' THEN 1 END) AS failed, " +
            "COUNT(CASE WHEN (ocr_status = 'pending' OR ocr_status IS NULL) AND product_type = 'single_transfer' THEN 1 END) AS singleTransfer, " +
            "COUNT(CASE WHEN (ocr_status = 'pending' OR ocr_status IS NULL) AND product_type = 'batch_transfer' THEN 1 END) AS batchTransfer, " +
            "COUNT(CASE WHEN (ocr_status = 'pending' OR ocr_status IS NULL) AND product_type = 'auto_transfer' THEN 1 END) AS autoTransfer, " +
            "COUNT(CASE WHEN (ocr_status = 'pending' OR ocr_status IS NULL) AND ocr_type = 'contact_product' THEN 1 END) AS contactProduct, " +
            "COUNT(CASE WHEN (ocr_status = 'pending' OR ocr_status IS NULL) AND ocr_type = 'desc_price_mask' THEN 1 END) AS descPriceMask, " +
            "COUNT(CASE WHEN (ocr_status = 'pending' OR ocr_status IS NULL) AND ocr_type = 'desc_price_extract' THEN 1 END) AS descPriceExtract, " +
            "COUNT(CASE WHEN (ocr_status = 'pending' OR ocr_status IS NULL) AND ocr_type = 'desc_contact_mask' THEN 1 END) AS descContactMask, " +
            "COUNT(CASE WHEN (ocr_status = 'pending' OR ocr_status IS NULL) AND ocr_type = 'image_contact_mask' THEN 1 END) AS imageContactMask " +
            "FROM ocr_task WHERE product_type IN ('single_transfer','batch_transfer','auto_transfer')")
    Map<String, Object> overviewTotals();

    @Select("SELECT " +
            "COUNT(CASE WHEN product_type = 'single_transfer' THEN 1 END) AS singleTransfer, " +
            "COUNT(CASE WHEN product_type = 'batch_transfer' THEN 1 END) AS batchTransfer, " +
            "COUNT(CASE WHEN product_type = 'auto_transfer' THEN 1 END) AS autoTransfer " +
            "FROM ocr_task WHERE product_type IN ('auto_transfer', 'batch_transfer', 'single_transfer') AND (ocr_status = 'pending' OR ocr_status IS NULL)")
    Map<String, Object> overviewTypeStats();

    @Select("SELECT " +
            "COUNT(CASE WHEN ocr_type = 'contact_product' THEN 1 END) AS contactProduct, " +
            "COUNT(CASE WHEN ocr_type = 'desc_price_mask' THEN 1 END) AS descPriceMask, " +
            "COUNT(CASE WHEN ocr_type = 'desc_price_extract' THEN 1 END) AS descPriceExtract, " +
            "COUNT(CASE WHEN ocr_type = 'desc_contact_mask' THEN 1 END) AS descContactMask, " +
            "COUNT(CASE WHEN ocr_type = 'image_contact_mask' THEN 1 END) AS imageContactMask " +
            "FROM ocr_task WHERE product_type IN ('auto_transfer', 'batch_transfer', 'single_transfer') AND (ocr_status = 'pending' OR ocr_status IS NULL)")
    Map<String, Object> overviewOcrTypeStats();

    @MapKey("userId")
    List<Map<String, Object>> selectUsersWithStats(
            @Param("offset") int offset,
            @Param("size") int size,
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    int selectUsersWithStatsCount(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    @MapKey("productId")
    List<Map<String, Object>> selectProductsWithUser(
            @Param("offset") int offset,
            @Param("size") int size,
            @Param("keyword") String keyword,
            @Param("userId") String userId,
            @Param("productType") String productType,
            @Param("ocrType") String ocrType);

    int selectProductsWithUserCount(
            @Param("keyword") String keyword,
            @Param("userId") String userId,
            @Param("productType") String productType,
            @Param("ocrType") String ocrType);

    List<Map<String,Object>> selectFilteredProductsWithUser(@Param("offset") int offset,
            @Param("size") int size, @Param("search") com.example.ht.ocrstats.ProductSearchFilter search);

    @MapKey("taskId")
    List<Map<String, Object>> selectProductResults(@Param("taskIds") List<Long> taskIds);

    @MapKey("timeLabel")
    List<Map<String, Object>> selectTrend(
            @Param("granularity") String granularity,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);
}