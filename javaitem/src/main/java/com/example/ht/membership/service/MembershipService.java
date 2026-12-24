package com.example.ht.membership.service;

import com.example.ht.common.PageResult;
import com.example.ht.dto.OrderCreateResponseDTO;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.membership.dto.*;
import com.example.ht.dto.CurrentMembershipDTO;

import com.example.ht.payment.dto.VirtualPayResponseDto;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 会员服务接口
 * 
 * @author ht
 * @since 2025-01-15
 * @update BlackJack 2026-01-12 增加小程序端会员购买相关方法
 * @update BlackJack 2026-01-12 增加卡密激活相关方法
 */
public interface MembershipService {

    /**
     * 获取会员套餐列表
     * 
     * @return 套餐列表
     */
    List<MembershipPlanDTO> getMembershipPlans();

    /**
     * 获取启用状态的会员套餐列表（包含权益）
     * 用于小程序端展示
     *
     * @return 套餐列表（包含权益信息）
     * @author BlackJack
     * @date 2026-01-12
     */
    List<MembershipPackageVO> getEnabledPackagesWithBenefits();

    /**
     * 获取套餐对比数据
     * 用于权益拦截界面展示各套餐权益对比
     *
     * @return 套餐对比数据
     * @author BlackJack
     * @date 2026-01-12
     */
    PackageCompareVO getPackageCompareData();

    /**
     * 微信支付购买会员（小程序端）
     * 创建支付订单，支付成功后自动开通会员
     *
     * @param userId 用户ID
     * @param packageId 套餐ID
     * @param httpRequest HTTP请求
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-12
     */
    PaymentResponseDTO purchaseMembershipByWechat(Long userId, Long packageId, String code, HttpServletRequest httpRequest);


    /**
     * 微信虚拟支付购买会员（小程序端）
     * 创建支付订单，支付成功后自动开通会员
     *
     * @param userId 用户ID
     * @param packageId 套餐ID
     * @param code 微信登录凭证
     * @param userIp 用户IP
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-12
     */
    VirtualPayResponseDto purchaseMembershipByWechatVirtualPay(Long userId, Long packageId, String code, String userIp) throws Exception;



    /**
     * 会员支付成功后开通会员
     * 实现会员时长叠加逻辑，创建user_membership记录
     *
     * @param userId 用户ID
     * @param packageId 套餐ID
     * @param orderNo 订单号
     * @author BlackJack
     * @date 2026-01-12
     */
    void activateMembershipAfterPayment(Long userId, Long packageId, String orderNo);

    /**
     * 计算会员到期时间（实现时长叠加逻辑）
     * - 如果用户无会员或会员已过期，从当前时间开始计算
     * - 如果用户已有会员且未过期，在原到期时间基础上叠加
     *
     * @param userId 用户ID
     * @param validDays 套餐有效期（天）
     * @return 计算后的到期时间
     * @author BlackJack
     * @date 2026-01-12
     */
    LocalDateTime calculateMembershipEndTime(Long userId, Integer validDays);

    /**
     * 卡密激活会员（小程序端）
     * 按顺序验证：存在→未使用→未过期→套餐匹配
     * 验证通过后激活卡密并开通会员
     *
     * @param userId 用户ID
     * @param cardAccount 卡号
     * @param packageId 套餐ID（用于验证套餐匹配）
     * @return 激活结果
     * @author BlackJack
     * @date 2026-01-12
     */
    CardActivateResultDTO activateCardByAccount(Long userId, String cardAccount, Long packageId);

    /**
     * 验证卡密（不激活）
     * 按顺序验证：存在→未使用→未过期→套餐匹配
     * 返回验证结果，用于前端预校验
     *
     * @param cardAccount 卡号
     * @param packageId 套餐ID
     * @return 验证结果（null表示验证通过，否则返回错误信息）
     * @author BlackJack
     * @date 2026-01-12
     */
    String validateCard(String cardAccount, Long packageId);

    /**
     * 根据价格范围查询套餐
     * 
     * @param minPrice 最小价格
     * @param maxPrice 最大价格
     * @return 套餐列表
     */
    List<MembershipPlanDTO> getPlansByPriceRange(Double minPrice, Double maxPrice);

    /**
     * 获取套餐详情
     * 
     * @param packageId 套餐ID
     * @return 套餐详情
     */
    MembershipPlanDTO getPlanDetail(Long packageId);

    /**
     * 购买会员
     * 
     * @param userId 用户ID
     * @param purchaseDTO 购买信息
     * @return 支付响应
     */
    PaymentResponseDTO purchaseMembership(Long userId, MembershipPurchaseDTO purchaseDTO,HttpServletRequest httpRequest);

    /**
     * 创建会员订单
     * @param userId
     * @param packageId
     * @param request
     * @return
     */
    OrderCreateResponseDTO createOrder(Long userId, Long packageId, HttpServletRequest request);

    /**
     * 获取用户会员状态
     * 
     * @param userId 用户ID
     * @return 会员状态
     */
    UserMembershipDTO getMembershipStatus(Long userId);

    /**
     * 获取用户卡密列表
     * 
     * @param userId 用户ID
     * @param page 页码
     * @param size 页大小
     * @param status 状态筛选
     * @return 卡密分页列表
     */
    PageResult<MembershipCardDTO> getUserCards(Long userId, Integer page, Integer size, Integer status);

    /**
     * 激活卡密
     * 
     * @param userId 用户ID
     * @param activateDTO 激活信息
     * @return 是否成功
     */
    boolean activateCard(Long userId, CardActivateDTO activateDTO);

    /**
     * 获取代理商套餐列表
     * 
     * @return 代理商套餐列表
     */
    List<AgentPlanDTO> getAgentPlans();

    /**
     * 购买代理商套餐
     * 
     * @param userId 用户ID
     * @param purchaseDTO 购买信息
     * @return 支付响应
     */
    PaymentResponseDTO purchaseAgent(Long userId, AgentPurchaseDTO purchaseDTO, HttpServletRequest httpRequest);

    /**
     * 生成卡密
     * 
     * @param packageId 套餐ID
     * @param quantity 生成数量
     * @param agentId 代理商ID（可选）
     * @return 生成的卡密列表
     */
    List<MembershipCardDTO> generateCards(Long packageId, Integer quantity, Long agentId);

    /**
     * 续费会员
     * 
     * @param userId 用户ID
     * @param packageId 套餐ID
     * @return 支付响应
     */
    PaymentResponseDTO renewMembership(Long userId, Long packageId);

    /**
     * 获取即将过期的会员
     * 
     * @param userId 用户ID
     * @return 即将过期的卡密列表
     */
    List<MembershipCardDTO> getExpiringSoonCards(Long userId);

    /**
     * 自动处理过期会员
     * 
     * @return 处理数量
     */
    Integer autoProcessExpiredMemberships();

    /**
     * 获取会员权益列表
     * 
     * @param userId 用户ID
     * @return 权益列表
     */
    List<String> getUserBenefits(Long userId);

    /**
     * 检查用户是否有指定权益
     * 
     * @param userId 用户ID
     * @param benefit 权益名称
     * @return 是否拥有
     */
    boolean hasUserBenefit(Long userId, String benefit);

    /**
     * 更新用户VIP状态
     * 
     * @param userId 用户ID
     */
    void updateUserVipStatus(Long userId);

    /**
     * 获取当前会员信息
     * 
     * @param userId 用户ID
     * @return 当前会员信息
     */
    CurrentMembershipDTO getCurrentMembership(Long userId);

    /**
     * 微信支付购买代理商（小程序端）
     * 创建支付订单，支付成功后自动开通会员
     *
     * @param userId 用户ID
     * @param packageId 套餐ID
     * @param httpRequest HTTP请求
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-12
     */
    PaymentResponseDTO PurchaseAgentsthroughWeChat(Long userId, Long packageId, String code, HttpServletRequest httpRequest);

    /**
     * 微信虚拟支付购买代理商套餐（小程序端）
     * 创建支付订单，支付成功后自动开通代理商套餐
     *
     * @param userId 用户ID
     * @param packageId 代理商套餐ID
     * @param code 微信登录凭证
     * @param userIp 用户IP
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-12
     */
    VirtualPayResponseDto purchaseAgentByWechatVirtualPay(Long userId, Long packageId, String code, String userIp) throws Exception;

    PageResult<AdminCardSecretDTO> getAgentCards(Long userId, Long isActivated, Integer page, Integer size, Integer status, Integer cardType);
    /**
     * 获取用户的代理商套餐列表 计算总卡密和已激活的卡密
     *
     * @param userId 用户ID
     * @return 当前会员信息
     */
    UserAgentDisDTO getUserAgentDis(Long userId);

    List<AdminPackage> getPackagelist();

    /**
     * 代理商 单独购买卡密
     * @param userId
     * @param packageId
     * @param quantity
     * @param httpRequest
     * @return
     */
    PaymentResponseDTO  PurchaseAgentsthroughWeChatalone(Long userId, Long packageId,Integer quantity, String code, HttpServletRequest httpRequest);

    /**
     * 微信虚拟支付单独购买卡密（小程序端）
     *
     * @param userId 用户ID
     * @param packageId 卡密套餐ID
     * @param code 微信登录凭证
     * @param quantity 购买数量
     * @param userIp 用户IP
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-12
     */
    VirtualPayResponseDto purchaseAgensthroughByWechatVirtualPayAlone(Long userId, Long packageId, Integer quantity, String code, String userIp) throws Exception;



    /**
     * 微信支付购买代理商卡密
     * 代理商付费购买代理商卡密（用于分发给下级用户激活代理商资格）
     *
     * @param userId 用户ID
     * @param agentPackageId 代理商套餐ID
     * @param quantity 购买数量
     * @param code 微信登录凭证
     * @return 支付响应
     * @author BlackJack
     * @date 2026-02-15
     */
    PaymentResponseDTO purchaseAgentCardByWechat(Long userId, Long agentPackageId, Integer quantity, String code, HttpServletRequest httpRequest);


    /**
     * 微信虚拟支付购买卡密（小程序端）
     *
     * @param userId 用户ID
     * @param packageId 卡密套餐ID
     * @param code 微信登录凭证
     * @param userIp 用户IP
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-12
     */
    VirtualPayResponseDto purchaseAgentCardByWechatVirtualPay(Long userId, Long packageId, Integer quantity, String code, String userIp) throws Exception;


}
