package com.example.ht.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.product.entity.UserSpecTemplate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UserSpecTemplateMapper extends BaseMapper<UserSpecTemplate> {

    // 根据用户ID查询模板列表
    List<UserSpecTemplate> selectByUserId(@Param("userId") Long userId);

    // 查询用户默认模板
    UserSpecTemplate selectDefaultTemplate(@Param("userId") Long userId);

    // 更新使用次数
    int updateUseCount(@Param("id") Long id, @Param("useCount") Integer useCount);

    /**
     * 批量插入模板规格
     * @param templates 模板列表
     * @return 插入数量
     */
    int batchInsert(@Param("list") List<UserSpecTemplate> templates);

    /**
     * 根据用户ID和模板名称删除模板
     * @param userId 用户ID
     * @param templateName 模板名称
     * @return 删除数量
     */
    int deleteByUserIdAndTemplateName(
            @Param("userId") Long userId,
            @Param("templateName") String templateName);

    int hardDeleteByUserIdAndTemplateName(Long userId, String templateName);
}