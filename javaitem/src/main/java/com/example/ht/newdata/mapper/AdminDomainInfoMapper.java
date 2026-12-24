package com.example.ht.newdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.newdata.entity.AdminDomainInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 域名信息表Mapper接口
 */
@Mapper
public interface AdminDomainInfoMapper extends BaseMapper<AdminDomainInfo> {

    /**
     * 根据域名查询域名信息
     * @param domain 域名
     * @return 域名信息
     */
    @Select("select * from admin_domain_info where domain = #{domain}")
    AdminDomainInfo findByDomain(String domain);

    /**
     * 根据类型查询域名列表
     * @param type 类型
     * @return 域名列表
     */
    @Select("select * from admin_domain_info where type = #{type}")
    List<AdminDomainInfo> findByType(String type);

    /**
     * 根据SSL状态查询域名列表
     * @param sslStatus SSL状态
     * @return 域名列表
     */
    @Select("select * from admin_domain_info where ssl_status = #{sslStatus}")
    List<AdminDomainInfo> findBySslStatus(String sslStatus);

    /**
     * 根据状态查询域名列表
     * @param status 状态
     * @return 域名列表
     */
    @Select("select * from admin_domain_info where status = #{status}")
    List<AdminDomainInfo> findByStatus(String status);
}