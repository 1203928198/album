package com.example.ht.newdata.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.newdata.entity.AdminReply;
import com.example.ht.common.PageResult;

import java.util.List;

/**
 * 自动回复信息表Service接口
 */
public interface AdminReplyService extends IService<AdminReply> {

    /**
     * 分页查询回复列表
     * 
     * @param page 页码
     * @param pageSize 每页数量
     * @return 回复列表
     */
    PageResult<AdminReply> getReplyList(Integer page, Integer pageSize);

    /**
     * 获取置顶回复列表
     * 
     * @return 置顶回复列表
     */
    List<AdminReply> getTopReplies();

    /**
     * 获取最新回复列表
     * 
     * @param limit 数量限制
     * @return 最新回复列表
     */
    List<AdminReply> getLatestReplies(Integer limit);

    /**
     * 添加回复
     * 
     * @param reply 回复信息
     * @return 是否成功
     */
    boolean addReply(AdminReply reply);

    /**
     * 更新回复
     * 
     * @param reply 回复信息
     * @return 是否成功
     */
    boolean updateReply(AdminReply reply);

    /**
     * 设置回复置顶状态
     * 
     * @param id 回复ID
     * @param isTop 是否置顶（1=置顶，0=不置顶）
     * @return 是否成功
     */
    boolean setReplyTop(Integer id, Integer isTop);
}