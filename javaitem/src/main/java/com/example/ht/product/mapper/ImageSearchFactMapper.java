package com.example.ht.product.mapper;

import com.example.ht.product.search.ImageSearchFactCandidate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ImageSearchFactMapper {
    List<ImageSearchFactCandidate> selectByEmbeddingIds(
            @Param("associationTable") String associationTable,
            @Param("embeddingIds") List<Long> embeddingIds,
            @Param("ownerUserIds") List<Long> ownerUserIds,
            @Param("rowLimit") int rowLimit
    );
}
