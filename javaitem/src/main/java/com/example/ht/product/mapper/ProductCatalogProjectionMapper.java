package com.example.ht.product.mapper;

import org.apache.ibatis.annotations.*;
import java.util.List;
import java.util.Map;

/** Used only while indexing, never by product search requests. */
@Mapper
public interface ProductCatalogProjectionMapper {
    @Select("<script>SELECT product_id AS productId,user_id AS userId FROM sys_product_viewer WHERE product_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    List<Map<String,Object>> viewers(@Param("ids") List<Long> ids);
    @Select("<script>SELECT product_id AS productId,code FROM sys_product_search_code WHERE state=1 AND product_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    List<Map<String,Object>> codes(@Param("ids") List<Long> ids);
    /** Includes old referenced docs, matching the former media function's MIME lookup. */
    @Select("<script>SELECT id AS docId,mime_type AS mimeType FROM sys_doc WHERE id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    List<Map<String,Object>> media(@Param("ids") List<Long> ids);
}
