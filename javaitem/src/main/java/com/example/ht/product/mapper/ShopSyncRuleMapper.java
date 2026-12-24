package com.example.ht.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.product.entity.ShopSyncRule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;


@Mapper
public interface ShopSyncRuleMapper extends BaseMapper<ShopSyncRule> {

    /**
     * 管理后台 - 分页查询同步规则，支持关键词跨表模糊搜索
     *
     * @param page      分页对象
     * @param keyword   关键词（匹配 sys_user.id、sys_user.nickname、shop_sync_rule.source_shop_id、shop_sync_rule.source_shop_name）
     * @param syncStatus 同步状态（可选）
     * @return 分页结果
     */
    IPage<ShopSyncRule> selectSyncRulesWithUser(@Param("page") Page<ShopSyncRule> page,
                                                 @Param("keyword") String keyword,
                                                 @Param("syncStatus") Integer syncStatus);

    List<Long> selectTaskRuleIdsByShops(@Param("shopA") String shopA,
                                         @Param("shopB") String shopB);

}
