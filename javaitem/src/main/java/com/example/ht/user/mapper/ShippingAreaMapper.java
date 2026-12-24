package com.example.ht.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.user.entity.ShippingArea;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface ShippingAreaMapper extends BaseMapper<ShippingArea> {
    List<ShippingArea> selectByTemplateId(@Param("templateId") Long templateId);

    int deleteByTemplateId(@Param("templateId") Long templateId);
}