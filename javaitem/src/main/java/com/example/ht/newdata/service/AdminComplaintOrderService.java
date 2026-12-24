package com.example.ht.newdata.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.newdata.entity.AdminComplaintOrder;
import com.example.ht.common.PageResult;

import java.util.List;

/**
 * 电商平台投诉订单表Service接口
 */
public interface AdminComplaintOrderService extends IService<AdminComplaintOrder> {

    /**
     * 分页查询投诉订单列表
     * 
     * @param page 页码
     * @param pageSize 每页数量
     * @param handleStatus 处理状态
     * @return 投诉订单列表
     */
    PageResult<AdminComplaintOrder> getComplaintOrderList(Integer page, Integer pageSize, String handleStatus);

    /**
     * 根据原订单号查询投诉订单
     * 
     * @param orderNo 原订单号
     * @return 投诉订单
     */
    AdminComplaintOrder getComplaintOrderByOrderNo(String orderNo);

    /**
     * 根据投诉订单号查询投诉订单
     * 
     * @param complaintOrderNo 投诉订单号
     * @return 投诉订单
     */
    AdminComplaintOrder getComplaintOrderByComplaintNo(String complaintOrderNo);

    /**
     * 添加投诉订单
     * 
     * @param complaintOrder 投诉订单
     * @return 是否成功
     */
    boolean addComplaintOrder(AdminComplaintOrder complaintOrder);

    /**
     * 更新投诉订单处理状态
     * 
     * @param id 投诉订单ID
     * @param handleStatus 处理状态
     * @param judgmentAmount 判决金额
     * @param judgmentReason 判决理由
     * @param platformNotice 平台通知
     * @param orderStatus 订单状态
     * @return 是否成功
     */
    boolean updateComplaintOrderStatus(Long id, String handleStatus, Double judgmentAmount, String judgmentReason, String platformNotice, String orderStatus);

    /**
     * 批量获取投诉订单列表
     * 
     * @param ids 投诉订单ID列表
     * @return 投诉订单列表
     */
    List<AdminComplaintOrder> getComplaintOrdersByIds(List<Long> ids);
}