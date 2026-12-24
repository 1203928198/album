package com.example.ht.newdata.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.newdata.entity.AdminCardSecret;
import com.example.ht.common.PageResult;

import java.util.List;

/**
 * 卡密信息表Service接口
 */
public interface AdminCardSecretService extends IService<AdminCardSecret> {

    /**
     * 分页查询卡密列表
     * 
     * @param page 页码
     * @param pageSize 每页数量
     * @param isActivated 激活状态（null表示全部）
     * @return 卡密列表
     */
    PageResult<AdminCardSecret> getCardSecretList(Integer page, Integer pageSize, Integer isActivated);

    /**
     * 根据卡密账户查询卡密信息
     * 
     * @param cardAccount 卡密账户
     * @return 卡密信息
     */
    AdminCardSecret getCardSecretByCardAccount(String cardAccount);

    /**
     * 根据用户ID查询卡密列表
     * 
     * @param userId 用户ID
     * @return 卡密列表
     */
    List<AdminCardSecret> getCardSecretsByUserId(Integer userId);

    /**
     * 添加卡密
     * 
     * @param cardSecret 卡密信息
     * @return 是否成功
     */
    boolean addCardSecret(AdminCardSecret cardSecret);

    /**
     * 批量添加卡密
     * 
     * @param cardSecrets 卡密信息列表
     * @return 是否成功
     */
    boolean batchAddCardSecrets(List<AdminCardSecret> cardSecrets);

    /**
     * 激活卡密
     * 
     * @param cardAccount 卡密账户
     * @param userId 用户ID
     * @return 是否成功
     */
    boolean activateCardSecret(String cardAccount, Long userId);

    /**
     * 根据激活状态查询卡密列表
     * 
     * @param isActivated 激活状态
     * @return 卡密列表
     */
    List<AdminCardSecret> getCardSecretsByActivatedStatus(Integer isActivated);
    
    /**
     * 根据代理商套餐ID查询卡密列表（分页）
     */
    PageResult<AdminCardSecret> getCardSecretsByAgentId(Long agentId, Integer page, Integer pageSize, Integer isActivated);
    
    /**
     * 根据会员套餐ID查询卡密列表（分页）
     */
    PageResult<AdminCardSecret> getCardSecretsByMemberId(Long memberId, Integer page, Integer pageSize, Integer isActivated);
    
    /**
     * 导出卡密列表
     */
    List<AdminCardSecret> getCardSecretsForExport(Long agentId, Long memberId, Long userId, Integer isActivated);
    
    /**
     * 按条件统计卡密数量
     */
    long countByCondition(Long agentId, Long memberId, Long userId, Integer isActivated);
}