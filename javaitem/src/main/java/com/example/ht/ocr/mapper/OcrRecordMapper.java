package com.example.ht.ocr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.ocr.entity.OcrRecord;
import org.apache.ibatis.annotations.MapKey;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface OcrRecordMapper extends BaseMapper<OcrRecord> {

    @Select("SELECT " +
            "COUNT(CASE WHEN ocr_status = 'pending' THEN 1 END) AS pending, " +
            "COUNT(CASE WHEN ocr_status = 'recognized' THEN 1 END) AS recognized, " +
            "COUNT(CASE WHEN ocr_status = 'failed' THEN 1 END) AS failed " +
            "FROM ocr_record")
    Map<String, Object> overviewTotals();

    @Select("SELECT " +
            "COUNT(CASE WHEN product_type = 'single_move' THEN 1 END) AS singleMove, " +
            "COUNT(CASE WHEN product_type = 'one_click_move' THEN 1 END) AS oneClickMove, " +
            "COUNT(CASE WHEN product_type = 'auto_move' THEN 1 END) AS autoMove " +
            "FROM ocr_record WHERE ocr_status = 'pending'")
    Map<String, Object> overviewTypeStats();

    @Select("SELECT " +
            "COUNT(CASE WHEN ocr_type = 'contact_product' THEN 1 END) AS contactProduct, " +
            "COUNT(CASE WHEN ocr_type = 'desc_price_mask' THEN 1 END) AS descPriceMask, " +
            "COUNT(CASE WHEN ocr_type = 'desc_price_extract' THEN 1 END) AS descPriceExtract, " +
            "COUNT(CASE WHEN ocr_type = 'desc_contact_mask' THEN 1 END) AS descContactMask, " +
            "COUNT(CASE WHEN ocr_type = 'image_contact_mask' THEN 1 END) AS imageContactMask " +
            "FROM ocr_record WHERE ocr_status = 'pending'")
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

    @MapKey("timeLabel")
    List<Map<String, Object>> selectTrend(
            @Param("granularity") String granularity,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);
}