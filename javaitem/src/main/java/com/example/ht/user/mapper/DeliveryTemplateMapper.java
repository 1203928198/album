package com.example.ht.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.user.entity.DeliveryTemplate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface DeliveryTemplateMapper extends BaseMapper<DeliveryTemplate> {
    List<DeliveryTemplate> selectByUserId(@Param("userId") Long userId);

    int updateDefaultStatus(@Param("userId") Long userId, @Param("templateId") Long templateId);

    int deleteTemplate(@Param("templateId") Long templateId);
}