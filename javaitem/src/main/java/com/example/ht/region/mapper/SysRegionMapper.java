package com.example.ht.region.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.region.entity.SysRegion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 行政区划Mapper接口
 * @author Truman
 */
@Mapper
public interface SysRegionMapper extends BaseMapper<SysRegion> {
    
    /**
     * 根据级别查询行政区划
     */
    @Select("SELECT * FROM sys_region WHERE level = #{level} ORDER BY code")
    List<SysRegion> selectByLevel(@Param("level") Integer level);
    
    /**
     * 根据父级代码查询子级行政区划
     */
    @Select("SELECT * FROM sys_region WHERE parent_code = #{parentCode} ORDER BY code")
    List<SysRegion> selectByParentCode(@Param("parentCode") String parentCode);
    
    /**
     * 根据代码查询行政区划
     */
    @Select("SELECT * FROM sys_region WHERE code = #{code}")
    SysRegion selectByCode(@Param("code") String code);
    
    /**
     * 搜索行政区划（支持模糊匹配）
     */
    @Select("SELECT * FROM sys_region WHERE name LIKE CONCAT('%', #{keyword}, '%') ORDER BY level, code")
    List<SysRegion> searchByName(@Param("keyword") String keyword);
    
    /**
     * 根据代码列表查询行政区划
     */
    @Select("<script>" +
            "SELECT * FROM sys_region WHERE code IN " +
            "<foreach collection='codes' item='code' open='(' separator=',' close=')'>" +
            "#{code}" +
            "</foreach>" +
            "ORDER BY level, code" +
            "</script>")
    List<SysRegion> selectByCodes(@Param("codes") List<String> codes);
}
