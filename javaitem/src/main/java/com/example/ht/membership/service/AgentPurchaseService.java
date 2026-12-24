package com.example.ht.membership.service;

import com.example.ht.common.PageResult;
import com.example.ht.membership.dto.*;
import com.example.ht.payment.dto.PaymentResponseDTO;

import java.math.BigDecimal;
import java.util.List;

/**
 * 代理商购买与批发服务接口
 * 处理代理商资格购买、批发购买卡密、卡密查询等业务
 *
 * @author BlackJack
 * @date 2026-01-12
 */
public interface AgentPurchaseService {

    // ==================== 代理商功能状态 ====================

    /**
     * 检查代理商功能是否启用
     *
     * @return 是否启用
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean isAgentEnabled();

    /**
     * 获取代理商功能状态信息
     *
     * @return 状态信息VO
     * @author BlackJack
     * @date 2026-01-12
     */
    AgentStatusVO getAgentStatus();

    // ==================== 代理商资格购买 ====================

    /**
     * 检查用户是否为代理商
     *
     * @param userId 用户ID
     * @return 是否为代理商
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean isAgent(Long userId);

    /**
     * 获取代理商信息
     *
     * @param userId 用户ID
     * @return 代理商信息VO，如果不是代理商返回null
     * @author BlackJack
     * @date 2026-01-12
     */
    AgentInfoVO getAgentInfo(Long userId);

    /**
     * 购买代理商资格
     * 创建购买记录并发起支付
     *
     * @param userId 用户ID
     * @param agentPackageId 代理商套餐ID
     * @return 支付响应
     * @author BlackJack
     * @date 2026-01-12
     */
    PaymentResponseDTO purchaseAgentQualification(Long userId, Long agentPackageId);

    /**
     * 处理代理商资格购买成功
     * 创建代理商记录并生成卡密
     *
     * @param orderNo 订单号
     * @author BlackJack
     * @date 2026-01-12
     */
    void handleAgentPurchaseSuccess(String orderNo);

    // ==================== 代理商卡密激活 ====================

    /**
     * 验证代理商卡密
     *
     * @param cardAccount 卡号
     * @return 错误信息，null表示验证通过
     */
    String validateAgentCard(String cardAccount);

    /**
     * 卡密激活代理商资格
     *
     * @param userId 用户ID
     * @param cardAccount 卡号
     * @return 激活结果
     */
    AgentCardActivateResultDTO activateAgentByCard(Long userId, String cardAccount, Long agentPackageId);

    // ==================== 批发购买卡密 ====================

    /**
     * 计算批发价格
     *
     * @param userId 用户ID（代理商）
     * @param membershipPackageId 会员套餐ID
     * @param quantity 购买数量
     * @return 批发价格信息
     * @author BlackJack
     * @date 2026-01-12
     */
    WholesalePriceVO calculateWholesalePrice(Long userId, Long membershipPackageId, Integer quantity);

    /**
     * 批发购买卡密
     *
     * @param userId 用户ID（代理商）
     * @param membershipPackageId 会员套餐ID
     * @param quantity 购买数量
     * @return 支付响应
     * @author BlackJack
     * @date 2026-01-12
     */
    PaymentResponseDTO wholesalePurchase(Long userId, Long membershipPackageId, Integer quantity);

    /**
     * 处理批发购买成功
     * 生成卡密
     *
     * @param orderNo 订单号
     * @author BlackJack
     * @date 2026-01-12
     */
    void handleWholesalePurchaseSuccess(String orderNo);

    // ==================== 代理商卡密查询 ====================

    /**
     * 获取代理商卡密列表（分页）
     *
     * @param userId 代理商用户ID
     * @param packageId 会员套餐ID（可选）
     * @param status 激活状态（可选）
     * @param cardType 卡密类型（可选）：1=会员卡密，2=代理商卡密
     * @param transferStatus 赠送状态（可选）：0=未赠送，1=已赠送，2=锁定中
     * @param page 页码
     * @param pageSize 每页数量
     * @return 卡密分页结果
     * @author BlackJack
     * @date 2026-01-12
     */
    PageResult<AgentCardVO> getAgentCards(Long userId, Long packageId, Integer status, Integer cardType, Integer transferStatus, Integer page, Integer pageSize);

    /**
     * 获取代理商卡密统计（按套餐分类）
     *
     * @param userId 代理商用户ID
     * @return 卡密统计列表
     * @author BlackJack
     * @date 2026-01-12
     */
    List<CardSummaryVO> getCardSummary(Long userId);

    /**
     * 获取单个卡密详情（用于复制分发）
     *
     * @param userId 代理商用户ID
     * @param cardId 卡密ID
     * @return 卡密详情
     * @author BlackJack
     * @date 2026-01-12
     */
    CardDetailVO getCardDetail(Long userId, Integer cardId);

    /**
     * 批量获取卡密（用于批量复制）
     *
     * @param userId 代理商用户ID
     * @param packageId 会员套餐ID
     * @param count 获取数量
     * @return 卡号列表
     * @author BlackJack
     * @date 2026-01-12
     */
    List<String> batchGetCardAccounts(Long userId, Long packageId, Integer count);
}
