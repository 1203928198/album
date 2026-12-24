package com.example.ht.mapper;

import com.example.ht.dto.ShopPopularityDTO;
import com.example.ht.dto.ShopPopularityQueryDTO;
import com.example.ht.dto.ShopPopularityStatisticsDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;

/**
 * 管理端店铺人气聚合查询。
 */
@Mapper
public interface AdminShopPopularityMapper {

    List<ShopPopularityDTO> selectPage(@Param("query") ShopPopularityQueryDTO query,
                                       @Param("globalBaseVisitCount") int globalBaseVisitCount,
                                       @Param("offset") long offset,
                                       @Param("limit") int limit);

    ShopPopularityStatisticsDTO selectStatistics(
            @Param("query") ShopPopularityQueryDTO query,
            @Param("globalBaseVisitCount") int globalBaseVisitCount);

    ShopPopularityDTO selectByUserId(@Param("userId") Long userId,
                                     @Param("globalBaseVisitCount") int globalBaseVisitCount);

    List<ShopPopularityDTO> selectByUserIds(
            @Param("userIds") Collection<Long> userIds,
            @Param("globalBaseVisitCount") int globalBaseVisitCount);
}
