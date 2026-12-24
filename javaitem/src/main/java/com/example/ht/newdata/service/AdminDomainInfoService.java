package com.example.ht.newdata.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.newdata.entity.AdminDomainInfo;
import com.example.ht.common.PageResult;

import java.util.List;

/**
 * 域名信息表Service接口
 */
public interface AdminDomainInfoService extends IService<AdminDomainInfo> {

    /**
     * 分页查询域名列表
     * @param page 页码
     * @param pageSize 每页数量
     * @param domain 域名（可选）
     * @param type 类型（可选）
     * @param status 状态（可选）
     * @return 分页结果
     */
    PageResult<AdminDomainInfo> getDomainInfoList(Integer page, Integer pageSize, String domain, String type, String status);

    /**
     * 根据域名获取域名信息
     * @param domain 域名
     * @return 域名信息
     */
    AdminDomainInfo getByDomain(String domain);

    /**
     * 根据类型获取域名列表
     * @param type 类型
     * @return 域名列表
     */
    List<AdminDomainInfo> getByType(String type);

    /**
     * 根据SSL状态获取域名列表
     * @param sslStatus SSL状态
     * @return 域名列表
     */
    List<AdminDomainInfo> getBySslStatus(String sslStatus);

    /**
     * 根据状态获取域名列表
     * @param status 状态
     * @return 域名列表
     */
    List<AdminDomainInfo> getByStatus(String status);

    /**
     * 添加域名信息
     * @param domainInfo 域名信息
     * @return 是否成功
     */
    boolean addDomainInfo(AdminDomainInfo domainInfo);

    /**
     * 更新域名信息
     * @param domainInfo 域名信息
     * @return 是否成功
     */
    boolean updateDomainInfo(AdminDomainInfo domainInfo);

    /**
     * 删除域名信息
     * @param id 域名ID
     * @return 是否成功
     */
    boolean deleteDomainInfo(Integer id);

    /**
     * 批量删除域名信息
     * @param ids 域名ID列表
     * @return 是否成功
     */
    boolean deleteDomainInfoBatch(List<Integer> ids);
}