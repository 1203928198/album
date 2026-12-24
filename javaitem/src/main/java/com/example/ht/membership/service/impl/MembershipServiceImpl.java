package com.example.ht.membership.service.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.commission.entity.CommissionAccount;
import com.example.ht.commission.mapper.CommissionAccountMapper;
import com.example.ht.commission.entity.CommissionAccountLogs;
import com.example.ht.commission.mapper.CommissionAccountLogsMapper;
import com.example.ht.common.PageResult;
import com.example.ht.common.ErrorCode;
import com.example.ht.config.WeChatMiniAppConfig;
import com.example.ht.dto.OrderCreateResponseDTO;
import com.example.ht.payment.dto.PaymentRequestDTO;
import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.payment.dto.PlatformPaymentRequest;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.enums.PaymentStatus;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.service.PlatformPaymentService;
import com.example.ht.newdata.entity.AdminPackageCard;
import com.example.ht.entity.CardPackage;
import com.example.ht.entity.OrderInfo;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.payment.service.VirtualPaymentService;
import com.example.ht.user.entity.User;
import com.example.ht.enums.OrderType;
import com.example.ht.entity.UserCard;
import com.example.ht.exception.BusinessException;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.membership.dto.*;
import com.example.ht.membership.entity.MembershipBenefitDefine;
import com.example.ht.membership.entity.MembershipPackageBenefit;
import com.example.ht.membership.mapper.CardPackageMapper;
import com.example.ht.membership.mapper.MembershipBenefitDefineMapper;
import com.example.ht.membership.mapper.MembershipPackageBenefitMapper;
import com.example.ht.membership.mapper.UserCardMapper;
import com.example.ht.membership.mapper.UserMembershipMapper;
import com.example.ht.membership.service.MembershipLevelValidator;
import com.example.ht.membership.service.MembershipService;
import com.example.ht.newdata.entity.AdminCardSecret;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.mapper.AdminCardSecretMapper;
import com.example.ht.newdata.mapper.AdminPackageMapper;
import com.example.ht.membership.util.AgentPriceUtil;
import com.example.ht.payment.service.PayService;
import com.example.ht.user.service.WeChatService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.example.ht.newdata.mapper.AdminPackageCardMapper;
import com.example.ht.membership.mapper.AgentPackageCardConfigMapper;
import com.example.ht.newdata.entity.AdminMemberAgentCard;
import com.example.ht.newdata.mapper.AdminMemberAgentCardMapper;
import com.example.ht.membership.entity.UserAgent;
import com.example.ht.membership.mapper.UserAgentMapper;

import com.example.ht.doc.entity.SysDoc;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.newdata.service.SystemConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 会员服务实现类
 * 
 * @author ht
 * @since 2025-01-15
 * @update BlackJack 2026-01-12 增加小程序端会员购买相关方法
 * @update BlackJack 2026-01-12 增加卡密激活相关方法
 * @update BlackJack 2026-01-15 增加等级校验逻辑，区分续费和升级处理
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MembershipServiceImpl implements MembershipService {

    /**
     * 用户端在售套餐的最大时长类型：5=年。
     * 会员有效期上限 2 年，6(2年)/7(3年) 属「两年现购」，不再在用户端售卖。
     */
    private static final int DURATION_TYPE_MAX_ON_SALE = 5;

    private final CardPackageMapper cardPackageMapper;
    private final UserCardMapper userCardMapper;
    private final UserMapper userMapper;
    private final PayService payService;
    private final PlatformPaymentService platformPaymentService;
    private final ObjectMapper objectMapper;
    private final AdminPackageMapper adminPackageMapper;
    private final MembershipBenefitDefineMapper benefitDefineMapper;
    private final MembershipPackageBenefitMapper packageBenefitMapper;
    private final UserMembershipMapper userMembershipMapper;
    private final AdminCardSecretMapper adminCardSecretMapper;
    private final OrderInfoMapper orderInfoMapper;
    private final AdminPackageCardMapper adminPackageCardMapper;
    private final AdminMemberAgentCardMapper  adminMemberAgentCardMapper;
    private final AgentPackageCardConfigMapper agentPackageCardConfigMapper;
    private final UserAgentMapper userAgentMapper;
    private final CommissionAccountMapper commissionAccountMapper;
    private final CommissionAccountLogsMapper commissionAccountLogsMapper;
    private final SystemConfigService systemConfigService;
    private final VirtualPaymentService virtualPaymentService;
    private final WeChatService weChatService;
    private final WeChatMiniAppConfig weChatMiniAppConfig;
    private final PaymentOrderMapper paymentOrderMapper;

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 年卡补差价按 360 天折算 */
    private static final int UPGRADE_YEAR_DAYS = 360;

    // 注入AgentService（使用membership模块的服务）
    private final com.example.ht.membership.service.AgentPurchaseService agentPurchaseService;
    private final com.example.ht.membership.service.AgentPackageService agentPackageService;
    
    // 注入等级校验器
    private final MembershipLevelValidator membershipLevelValidator;

    // 注入通知服务
    private final com.example.ht.push.service.PushNotificationService pushNotificationService;

    @Autowired(required = false)
    private SysDocService sysDocService;

    @Override
    public List<MembershipPlanDTO> getMembershipPlans() {
        log.info("获取会员套餐列表");
        List<MembershipPlanDTO> plans = cardPackageMapper.selectEnabledPlans();
        
        // 解析权益JSON
        plans.forEach(this::parseBenefits);
        
        return plans;
    }

    /**
     * 获取客户端IP地址
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }

        // 处理多级代理的情况
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }

        return ip;
    }

    /**
     * 获取启用状态的会员套餐列表（包含权益）
     * 用于小程序端展示
     *
     * @return 套餐列表（包含权益信息）
     * @author BlackJack
     * @date 2026-01-12
     * @update BlackJack 2026-01-12 增加durationText字段转换
     */
    @Override
    public List<MembershipPackageVO> getEnabledPackagesWithBenefits() {
        log.info("获取启用状态的会员套餐列表（包含权益）");
        
        // 查询所有启用状态的套餐（会员有效期上限 2 年，不再售卖「2年/3年」现购套餐）
        LambdaQueryWrapper<AdminPackage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AdminPackage::getStatus, AdminPackage.STATUS_ENABLED)
               .eq(AdminPackage::getDeleted, 0)
               .and(w -> w.isNull(AdminPackage::getDurationType)
                          .or()
                          .le(AdminPackage::getDurationType, DURATION_TYPE_MAX_ON_SALE))
               .orderByAsc(AdminPackage::getLevel)
               .orderByAsc(AdminPackage::getId);

        List<AdminPackage> packages = adminPackageMapper.selectList(wrapper);

        // 转换为VO并填充权益信息
        return packages.stream().map(pkg -> {
            MembershipPackageVO vo = new MembershipPackageVO();
            vo.setId(pkg.getId().longValue());
            vo.setPackageName(pkg.getPackageName());
            vo.setLevel(pkg.getLevel());
            vo.setPrice(pkg.getPrice());
            vo.setOriginalPrice(pkg.getOriginalPrice());
            vo.setValidDays(pkg.getValidDays());
            vo.setStorageSize(pkg.getStorageSize());
            vo.setUnit(pkg.getUnit());
            vo.setDurationType(pkg.getDurationType());
            vo.setDurationText(getDurationText(pkg.getDurationType()));
            vo.setDescription(pkg.getDescription());
            
            // 查询套餐权益
            vo.setBenefits(getPackageBenefitVOs(pkg.getId().longValue()));
            
            return vo;
        }).collect(Collectors.toList());
    }

    /**
     * 根据时长类型获取显示文本
     *
     * @param durationType 时长类型
     * @return 显示文本
     * @author BlackJack
     * @date 2026-01-12
     */
    private String getDurationText(Integer durationType) {
        if (durationType == null) {
            return "月";
        }
        switch (durationType) {
            case 1: return "周";
            case 2: return "月";
            case 3: return "季";
            case 4: return "半年";
            case 5: return "年";
            case 6: return "2年";
            case 7: return "3年";
            default: return "月";
        }
    }

    /**
     * 获取套餐对比数据
     * 用于权益拦截界面展示各套餐权益对比
     *
     * @return 套餐对比数据
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public PackageCompareVO getPackageCompareData() {
        log.info("获取套餐对比数据");
        
        PackageCompareVO result = new PackageCompareVO();
        
        // 1. 获取所有启用的权益定义
        LambdaQueryWrapper<MembershipBenefitDefine> benefitWrapper = new LambdaQueryWrapper<>();
        benefitWrapper.eq(MembershipBenefitDefine::getStatus, MembershipBenefitDefine.STATUS_ENABLED)
                      .eq(MembershipBenefitDefine::getDeleted, 0)
                      .orderByAsc(MembershipBenefitDefine::getSortOrder);
        
        List<MembershipBenefitDefine> allBenefits = benefitDefineMapper.selectList(benefitWrapper);
        
        // 转换为对比项（使用 ArrayList 确保可变）
        List<PackageCompareVO.BenefitCompareItem> benefitItems = new ArrayList<>(allBenefits.stream().map(b -> {
            PackageCompareVO.BenefitCompareItem item = new PackageCompareVO.BenefitCompareItem();
            item.setBenefitId(b.getId());
            item.setBenefitName(b.getBenefitName());
            item.setBenefitIcon(b.getBenefitIcon());
            item.setBenefitDesc(b.getBenefitDesc());
            return item;
        }).collect(Collectors.toList()));

        // 在权益列表最前面添加"云空间"虚拟权益
        PackageCompareVO.BenefitCompareItem cloudStorageBenefit = new PackageCompareVO.BenefitCompareItem();
        cloudStorageBenefit.setBenefitId(-1L);
        cloudStorageBenefit.setBenefitName("云空间");
        cloudStorageBenefit.setBenefitIcon(null);
        cloudStorageBenefit.setBenefitDesc("套餐提供的云存储空间大小");
        benefitItems.add(0, cloudStorageBenefit);

        result.setAllBenefits(benefitItems);
        
        // 2. 获取所有启用的套餐
        LambdaQueryWrapper<AdminPackage> packageWrapper = new LambdaQueryWrapper<>();
        packageWrapper.eq(AdminPackage::getStatus, AdminPackage.STATUS_ENABLED)
                      .eq(AdminPackage::getDeleted, 0)
                      // 与套餐列表同口径：对比表不再出现「2年/3年」现购套餐
                      .and(w -> w.isNull(AdminPackage::getDurationType)
                                 .or()
                                 .le(AdminPackage::getDurationType, DURATION_TYPE_MAX_ON_SALE))
                      .orderByAsc(AdminPackage::getLevel)
                      .orderByAsc(AdminPackage::getId);
        
        List<AdminPackage> packages = adminPackageMapper.selectList(packageWrapper);
        
        // 3. 为每个套餐构建权益对比数据
        List<PackageCompareVO.PackageCompareItem> packageItems = packages.stream().map(pkg -> {
            PackageCompareVO.PackageCompareItem item = new PackageCompareVO.PackageCompareItem();
            item.setPackageId(pkg.getId().longValue());
            item.setPackageName(pkg.getPackageName());
            item.setPrice(pkg.getPrice());
            item.setValidDays(pkg.getValidDays());
            item.setStorageSize(pkg.getStorageSize());
            
            // 查询该套餐的权益关联
            List<MembershipPackageBenefit> packageBenefits = packageBenefitMapper.selectByPackageId(pkg.getId().longValue());
            Map<Long, MembershipPackageBenefit> benefitMap = packageBenefits.stream()
                    .collect(Collectors.toMap(MembershipPackageBenefit::getBenefitId, pb -> pb));
            
            // 为每个权益构建对比项（使用 ArrayList 确保可变）
            List<PackageCompareVO.PackageBenefitCompareItem> benefitCompareItems = new ArrayList<>(allBenefits.stream().map(b -> {
                PackageCompareVO.PackageBenefitCompareItem compareItem = new PackageCompareVO.PackageBenefitCompareItem();
                compareItem.setBenefitId(b.getId());

                MembershipPackageBenefit pb = benefitMap.get(b.getId());
                if (pb != null && pb.getIsEnabled() != null && pb.getIsEnabled() == 1) {
                    compareItem.setIncluded(true);
                    compareItem.setBenefitValue(pb.getBenefitValue());
                } else {
                    compareItem.setIncluded(false);
                    compareItem.setBenefitValue(null);
                }

                return compareItem;
            }).collect(Collectors.toList()));

            // 在权益列表最前面添加"云空间"虚拟权益值
            PackageCompareVO.PackageBenefitCompareItem cloudStorageItem = new PackageCompareVO.PackageBenefitCompareItem();
            cloudStorageItem.setBenefitId(-1L);
            // 拼接空间大小和单位，如 "100G" 或 "1T"
            String storageValue = "";
            if (pkg.getStorageSize() != null && !pkg.getStorageSize().isEmpty()) {
                storageValue = pkg.getStorageSize();
                if (pkg.getUnit() != null && !pkg.getUnit().isEmpty()) {
                    storageValue += pkg.getUnit();
                }
            }
            cloudStorageItem.setIncluded(storageValue != null && !storageValue.isEmpty());
            cloudStorageItem.setBenefitValue(storageValue.isEmpty() ? null : storageValue);
            benefitCompareItems.add(0, cloudStorageItem);

            item.setBenefits(benefitCompareItems);
            return item;
        }).collect(Collectors.toList());
        
        result.setPackages(packageItems);
        
        return result;
    }

    /**
     * 获取套餐的权益VO列表
     *
     * @param packageId 套餐ID
     * @return 权益VO列表
     * @author BlackJack
     * @date 2026-01-12
     */
    private List<PackageBenefitVO> getPackageBenefitVOs(Long packageId) {
        // 查询套餐权益关联
        List<MembershipPackageBenefit> packageBenefits = packageBenefitMapper.selectByPackageId(packageId);
        if (packageBenefits.isEmpty()) {
            return new ArrayList<>();
        }
        
        // 获取所有权益ID
        List<Long> benefitIds = packageBenefits.stream()
                .map(MembershipPackageBenefit::getBenefitId)
                .collect(Collectors.toList());
        
        // 批量查询权益详情
        List<MembershipBenefitDefine> benefits = benefitDefineMapper.selectBatchIds(benefitIds);
        Map<Long, MembershipBenefitDefine> benefitMap = benefits.stream()
                .collect(Collectors.toMap(MembershipBenefitDefine::getId, b -> b));
        
        // 组装结果
        return packageBenefits.stream()
                .filter(pb -> pb.getIsEnabled() != null && pb.getIsEnabled() == 1)
                .map(pb -> {
                    PackageBenefitVO vo = new PackageBenefitVO();
                    vo.setBenefitId(pb.getBenefitId());
                    vo.setIsEnabled(pb.getIsEnabled() == 1);
                    vo.setBenefitValue(pb.getBenefitValue());
                    
                    MembershipBenefitDefine benefit = benefitMap.get(pb.getBenefitId());
                    if (benefit != null) {
                        vo.setBenefitName(benefit.getBenefitName());
                        vo.setBenefitIcon(benefit.getBenefitIcon());
                        vo.setBenefitDesc(benefit.getBenefitDesc());
                    }
                    
                    return vo;
                }).collect(Collectors.toList());
    }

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
     * @update BlackJack 2026-01-13 修复订单不存在问题，在调用支付前创建OrderInfo记录
     * @update BlackJack 2026-01-14 改用PlatformPaymentService实现平台收款
     * @update BlackJack 2026-01-15 增加等级校验，禁止降级购买
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentResponseDTO purchaseMembershipByWechat(Long userId, Long packageId, String code, javax.servlet.http.HttpServletRequest httpRequest) {
        log.info("用户 {} 微信支付购买会员套餐 {}", userId, packageId);

        // 查询套餐信息
        AdminPackage adminPackage = adminPackageMapper.selectById(packageId.intValue());

        checkBuyMembershipEnable(userId, packageId, adminPackage);

        OrderInfo orderInfo = createMembershipOrder(userId, packageId, adminPackage);
        
        // 获取客户端IP
        String clientIp = getClientIp(httpRequest);

        // 构建平台支付请求
        PlatformPaymentRequest platformRequest = PlatformPaymentRequest.builder()
                .userId(userId)
                .bizOrderNo(orderInfo.getOrderNo())
                .amount(orderInfo.getTotalAmount())
                .orderType(OrderType.MEMBERSHIP.name())
                .subject("会员购买-" + adminPackage.getPackageName())
                .clientIp(clientIp)
                .payerWxCode(code)
                .build();

        // 调用平台支付服务
        return platformPaymentService.createPlatformPayment(platformRequest);
    }

    /**
     * 微信虚拟支付购买会员（小程序端）
     * 创建支付订单，支付成功后自动开通会员
     *
     * @param userId 用户ID
     * @param packageId 套餐ID
     * @param code 微信支付凭证
     * @param userIp 用户IP
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public VirtualPayResponseDto purchaseMembershipByWechatVirtualPay(Long userId,
                                                                      Long packageId, String code, String userIp) throws Exception {
        log.info("用户 {} 微信支付购买会员套餐 {}", userId, packageId);

        // 查询套餐信息
        AdminPackage adminPackage = adminPackageMapper.selectById(packageId.intValue());

        checkBuyMembershipEnable(userId, packageId, adminPackage);

        OrderInfo orderInfo = createMembershipOrder(userId, packageId, adminPackage);

        // 同步创建支付订单
        PaymentOrder paymentOrder = new PaymentOrder();
        paymentOrder.setBizOrderNo(orderInfo.getOrderNo());
        paymentOrder.setUserId(userId);
        paymentOrder.setPayMethod("WECHAT_VIRTUAL_PAY");
        paymentOrder.setPayType("WECHAT");
        paymentOrder.setPayScene("MINI_PROGRAM");
        // 格式化时间戳为LocalDateTime
        paymentOrder.setCreateTime(LocalDateTime.now());
        paymentOrder.setPayStatus(PaymentStatus.PENDING.getCode());
        paymentOrder.setPaymentAmount(orderInfo.getTotalAmount());
        paymentOrder.setCurrency("CNY");
        paymentOrder.setClientIp(userIp);
        String payOrderNo = "PAY" + System.currentTimeMillis() + IdUtil.randomUUID().substring(0, 8);
        paymentOrder.setPayOrderNo(payOrderNo);
        paymentOrderMapper.insert(paymentOrder);

        // 调用虚拟支付服务创建支付响应
        VirtualPayResponseDto payResponse = virtualPaymentService.createPayResponse(orderInfo.getOrderNo(),
                orderInfo.getTotalAmount(),
                orderInfo.getTotalAmount(),
                1,
                adminPackage.getMpProductId(), code, OrderType.MEMBERSHIP.getName());
        return payResponse;
    }



    /**
     * 校验用户能否购买会员
     * @param userId
     * @param packageId
     * @param adminPackage
     */
    private void checkBuyMembershipEnable(Long userId, Long packageId, AdminPackage adminPackage) {
        if (adminPackage == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "套餐不存在");
        }
        if (adminPackage.getStatus() != AdminPackage.STATUS_ENABLED) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "套餐已禁用");
        }
        if (adminPackage.getDeleted() != null && adminPackage.getDeleted() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "套餐不存在");
        }

        // 等级校验：在发起支付前校验用户是否可以购买该套餐
        LevelCheckResult levelCheck = membershipLevelValidator.checkPurchaseLevel(userId, packageId);
        if (!levelCheck.isAllowed()) {
            log.warn("用户 {} 购买套餐 {} 等级校验失败: {}", userId, packageId, levelCheck.getMessage());
            throw new BusinessException(ErrorCode.BAD_REQUEST, levelCheck.getMessage());
        }
        log.info("用户 {} 购买套餐 {} 等级校验通过，购买类型: {}", userId, packageId, levelCheck.getPurchaseType());
    }

    private OrderInfo createMembershipOrder(Long userId, Long packageId, AdminPackage adminPackage) {
        // 生成订单号
        String orderNo = "MEMBER_" + System.currentTimeMillis() + "_" + userId;

        // 创建会员购买订单记录（PaymentSuccessDispatcher需要从order_info表查询订单）
        OrderInfo orderInfo = new OrderInfo();
        orderInfo.setOrderNo(orderNo);
        orderInfo.setOrderType(OrderType.MEMBERSHIP.getCode());  // 2=会员订单
        orderInfo.setUserId(userId);
        orderInfo.setSellerId(0L);  // 平台订单，无卖家
        orderInfo.setProductId(packageId);  // 套餐ID
        orderInfo.setProductName(adminPackage.getPackageName());
        orderInfo.setProductImage(resolvePackageIconUrl(adminPackage.getIconDocId()));  // 解析套餐图标URL
        orderInfo.setQuantity(1);
        orderInfo.setUnitPrice(adminPackage.getPrice());
        LevelCheckResult levelCheck = membershipLevelValidator.checkPurchaseLevel(userId, packageId);
        User user = userMapper.selectById(userId);
        BigDecimal payAmount = resolveMembershipPayAmount(user, adminPackage, levelCheck.getPurchaseType());
        orderInfo.setTotalAmount(payAmount);
        orderInfo.setOrderStatus(0);  // 待付款
        orderInfo.setPayStatus(0);    // 未支付
        orderInfo.setCreateTime(LocalDateTime.now());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfo.setDeleted(0);
        orderInfoMapper.insert(orderInfo);

        log.info("创建会员购买订单记录成功: orderNo={}, packageId={}, packagePrice={}, payAmount={}, purchaseType={}",
                orderNo, packageId, adminPackage.getPrice(), payAmount, levelCheck.getPurchaseType());
        return orderInfo;
    }

    /** 升级补差价：目标价 - 旧价×剩余天数/360（年卡），最低 0.01 */
    private BigDecimal resolveMembershipPayAmount(User user, AdminPackage adminPackage, String purchaseType) {
        BigDecimal target = adminPackage.getPrice() == null ? BigDecimal.ZERO : adminPackage.getPrice();
        if (!LevelCheckResult.TYPE_UPGRADE.equals(purchaseType) || user == null || user.getPackageId() == null) {
            return target;
        }
        AdminPackage current = adminPackageMapper.selectById(user.getPackageId().intValue());
        if (current == null || current.getPrice() == null) {
            return target;
        }
        BigDecimal unused = resolveUnusedPackageValue(user, current);
        BigDecimal pay = target.subtract(unused).setScale(2, RoundingMode.HALF_UP);
        BigDecimal minPay = new BigDecimal("0.01");
        return pay.compareTo(minPay) < 0 ? minPay : pay;
    }

    /** 到期当天有效；年卡按 360 天折算，剩余天数不封顶 */
    private BigDecimal resolveUnusedPackageValue(User user, AdminPackage current) {
        long remainingDays = resolveUpgradeRemainDays(user);
        if (remainingDays <= 0 || current.getPrice() == null) {
            return BigDecimal.ZERO;
        }
        int baseDays = upgradeValueDays(current);
        return current.getPrice()
                .multiply(BigDecimal.valueOf(remainingDays))
                .divide(BigDecimal.valueOf(baseDays), 4, RoundingMode.HALF_UP);
    }

    /** 剩余价值超过目标价时，多出的部分折成新套餐天数 */
    private int resolveUpgradeBonusDays(User user, AdminPackage target) {
        if (user == null || user.getPackageId() == null || target.getPrice() == null || target.getPrice().signum() <= 0) {
            return 0;
        }
        AdminPackage current = adminPackageMapper.selectById(user.getPackageId().intValue());
        if (current == null || current.getPrice() == null) {
            return 0;
        }
        BigDecimal unused = resolveUnusedPackageValue(user, current);
        if (unused.compareTo(target.getPrice()) <= 0) {
            return 0;
        }
        int baseDays = upgradeValueDays(target);
        return unused.subtract(target.getPrice())
                .multiply(BigDecimal.valueOf(baseDays))
                .divide(target.getPrice(), 0, RoundingMode.DOWN)
                .intValue();
    }

    private long resolveUpgradeRemainDays(User user) {
        if (user == null || user.getVipExpireTime() == null) {
            return 0;
        }
        LocalDate today = LocalDate.now();
        LocalDate expireDate = user.getVipExpireTime().toLocalDate();
        if (expireDate.isBefore(today)) {
            return 0;
        }
        return ChronoUnit.DAYS.between(today, expireDate) + 1;
    }

    private int upgradeValueDays(AdminPackage pkg) {
        int validDays = pkg.getValidDays() != null && pkg.getValidDays() > 0 ? pkg.getValidDays() : 365;
        if (validDays >= 300 && validDays <= 366) {
            return UPGRADE_YEAR_DAYS;
        }
        return validDays;
    }

    private LocalDateTime[] resolveMembershipPeriod(User user, AdminPackage adminPackage, String purchaseType) {
        LocalDateTime now = LocalDateTime.now();
        int validDays = adminPackage.getValidDays() == null ? 0 : adminPackage.getValidDays();
        if (LevelCheckResult.TYPE_UPGRADE.equals(purchaseType)) {
            int bonusDays = resolveUpgradeBonusDays(user, adminPackage);
            return new LocalDateTime[]{now, now.plusDays((long) validDays + bonusDays)};
        }
        if (user.getVipExpireTime() == null || user.getVipExpireTime().isBefore(now)) {
            return new LocalDateTime[]{now, now.plusDays(validDays)};
        }
        return new LocalDateTime[]{user.getVipExpireTime(), user.getVipExpireTime().plusDays(validDays)};
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderCreateResponseDTO createOrder(Long userId, Long packageId, HttpServletRequest request) {
        // 查询套餐信息
        AdminPackage adminPackage = adminPackageMapper.selectById(packageId.intValue());

        checkBuyMembershipEnable(userId, packageId, adminPackage);

        OrderInfo orderInfo = createMembershipOrder(userId, packageId, adminPackage);

        OrderCreateResponseDTO response = new OrderCreateResponseDTO();
        response.setOrderNo(orderInfo.getOrderNo());
        response.setPayAmount(orderInfo.getTotalAmount().toString());
        response.setStatus("CREATED");
        response.setCreateTime(orderInfo.getCreateTime().format(FORMATTER));

        log.info("用户{}成功创建订单{}", userId, orderInfo.getOrderNo());
        return response;
    }

    /**
     * 会员支付成功后开通会员
     * 实现会员时长叠加逻辑，创建user_membership记录
     * 区分续费和升级的处理逻辑：
     * - 续费：保持package_id不变，时长叠加
     * - 升级：更新package_id，时长叠加
     *
     * @param userId 用户ID
     * @param packageId 套餐ID
     * @param orderNo 订单号
     * @author BlackJack
     * @date 2026-01-12
     * @update BlackJack 2026-01-15 区分续费和升级的处理逻辑
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void activateMembershipAfterPayment(Long userId, Long packageId, String orderNo) {
        log.info("支付成功后开通会员: userId={}, packageId={}, orderNo={}", userId, packageId, orderNo);
        
        // 查询套餐信息
        AdminPackage adminPackage = adminPackageMapper.selectById(packageId.intValue());
        if (adminPackage == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "套餐不存在");
        }
        
        // 查询用户信息
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        
        // 执行等级校验，获取购买类型
        LevelCheckResult levelCheck = membershipLevelValidator.checkPurchaseLevel(userId, packageId);
        String purchaseType = levelCheck.getPurchaseType();
        log.info("会员激活购买类型: userId={}, packageId={}, purchaseType={}", userId, packageId, purchaseType);
        
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime[] period = resolveMembershipPeriod(user, adminPackage, purchaseType);
        LocalDateTime startTime = period[0];
        LocalDateTime endTime = period[1];
        
        // 根据购买类型处理package_id
        Long finalPackageId;
        if (LevelCheckResult.TYPE_RENEWAL.equals(purchaseType)) {
            // 续费：保持package_id不变
            finalPackageId = user.getPackageId() != null ? user.getPackageId() : packageId;
            log.info("续费处理：保持原套餐ID={}", finalPackageId);
        } else {
            // 新开通或升级：更新package_id为新套餐
            finalPackageId = packageId;
            log.info("新开通/升级处理：更新套餐ID={}", finalPackageId);
        }
        
        // 更新用户会员状态
        user.setIsVip(1);
        user.setPackageId(finalPackageId);
        user.setVipExpireTime(endTime);
        userMapper.updateById(user);
        
        // 创建会员记录
        com.example.ht.membership.entity.UserMembership membership = new com.example.ht.membership.entity.UserMembership();
        membership.setUserId(userId);
        membership.setPackageId(packageId);  // 记录实际购买的套餐ID
        membership.setSourceType(com.example.ht.membership.entity.UserMembership.SOURCE_TYPE_WECHAT_PAY);
        membership.setSourceId(orderNo);
        membership.setStartTime(startTime);
        membership.setEndTime(endTime);
        membership.setStatus(com.example.ht.membership.entity.UserMembership.STATUS_ACTIVE);
        membership.setCreateTime(now);
        membership.setUpdateTime(now);
        
        userMembershipMapper.insert(membership);
        
        log.info("会员开通成功: userId={}, packageId={}, purchaseType={}, startTime={}, endTime={}", 
                userId, finalPackageId, purchaseType, startTime, endTime);
    }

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
    @Override
    public LocalDateTime calculateMembershipEndTime(Long userId, Integer validDays) {
        log.info("计算会员到期时间: userId={}, validDays={}", userId, validDays);
        
        // 查询用户信息
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startTime;
        
        // 判断用户当前会员状态
        if (user.getVipExpireTime() == null || user.getVipExpireTime().isBefore(now)) {
            // 无会员或已过期：从当前时间开始
            startTime = now;
            log.info("用户无会员或已过期，从当前时间开始计算");
        } else {
            // 有会员且未过期：从原到期时间开始叠加
            startTime = user.getVipExpireTime();
            log.info("用户有会员且未过期，从原到期时间 {} 开始叠加", startTime);
        }
        
        // 计算新的到期时间
        LocalDateTime endTime = startTime.plusDays(validDays);
        log.info("计算后的到期时间: {}", endTime);
        
        return endTime;
    }

    /**
     * 卡密激活会员（小程序端）
     * 按顺序验证：存在→未使用→未过期→套餐匹配→等级校验
     * 验证通过后激活卡密并开通会员
     * 区分续费和升级的处理逻辑：
     * - 续费：保持package_id不变，时长叠加
     * - 升级：更新package_id，时长叠加
     *
     * @param userId 用户ID
     * @param cardAccount 卡号
     * @param packageId 套餐ID（用于验证套餐匹配）
     * @return 激活结果
     * @author BlackJack
     * @date 2026-01-12
     * @update BlackJack 2026-01-15 增加等级校验，禁止降级激活，区分续费和升级处理
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public CardActivateResultDTO activateCardByAccount(Long userId, String cardAccount, Long packageId) {
        log.info("用户 {} 激活卡密: cardAccount={}, packageId={}", userId, cardAccount, packageId);
        
        // 1. 验证卡密（按顺序：存在→未使用→未过期→套餐匹配）
        String validationError = validateCard(cardAccount, packageId);
        if (validationError != null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, validationError);
        }
        
        // 2. 查询卡密信息（验证通过后再次查询以获取完整信息）
        AdminCardSecret card = adminCardSecretMapper.findByCardAccount(cardAccount);
        
        // 3. 查询套餐信息
        AdminPackage adminPackage = adminPackageMapper.selectById(card.getPackageId().intValue());
        if (adminPackage == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "套餐不存在");
        }
        
        // 4. 查询用户信息
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        
        // 5. 等级校验：在激活前校验用户是否可以使用该卡密
        LevelCheckResult levelCheck = membershipLevelValidator.checkPurchaseLevel(userId, card.getPackageId());
        if (!levelCheck.isAllowed()) {
            // 降级时使用卡密专用的错误信息
            String errorMessage = "您当前是" + levelCheck.getCurrentPackageName() + "会员，该卡密对应的套餐等级较低，无法激活";
            log.warn("用户 {} 激活卡密 {} 等级校验失败: {}", userId, cardAccount, errorMessage);
            throw new BusinessException(ErrorCode.BAD_REQUEST, errorMessage);
        }
        String purchaseType = levelCheck.getPurchaseType();
        log.info("用户 {} 激活卡密 {} 等级校验通过，购买类型: {}", userId, cardAccount, purchaseType);

        // 6. 激活卡密（更新状态、记录使用者、使用时间）
        LocalDateTime now = LocalDateTime.now();
        card.setIsActivated(AdminCardSecret.ACTIVATED_YES);
        card.setUserId(userId);
       // card.setUsedTime(now);
        card.setUpdateTime(now);
        adminCardSecretMapper.updateById(card);

        log.info("卡密激活成功: cardAccount={}, userId={}", cardAccount, userId);
        
        LocalDateTime[] period = resolveMembershipPeriod(user, adminPackage, purchaseType);
        LocalDateTime startTime = period[0];
        LocalDateTime endTime = period[1];
        
        // 8. 根据购买类型处理package_id
        Long finalPackageId;
        if (LevelCheckResult.TYPE_RENEWAL.equals(purchaseType)) {
            // 续费：保持package_id不变
            finalPackageId = user.getPackageId() != null ? user.getPackageId() : card.getPackageId();
            log.info("卡密续费处理：保持原套餐ID={}", finalPackageId);
        } else {
            // 新开通或升级：更新package_id为新套餐
            finalPackageId = card.getPackageId();
            log.info("卡密新开通/升级处理：更新套餐ID={}", finalPackageId);
        }
        
        // 9. 更新用户会员状态
        user.setIsVip(1);
        user.setPackageId(finalPackageId);
        user.setVipExpireTime(endTime);
        userMapper.updateById(user);
        
        // 10. 创建会员记录
        com.example.ht.membership.entity.UserMembership membership = new com.example.ht.membership.entity.UserMembership();
        membership.setUserId(userId);
        membership.setPackageId(card.getPackageId());  // 记录实际激活的卡密对应的套餐ID
        membership.setSourceType(com.example.ht.membership.entity.UserMembership.SOURCE_TYPE_CARD_ACTIVATE);
        membership.setSourceId(cardAccount);
        membership.setStartTime(startTime);
        membership.setEndTime(endTime);
        membership.setStatus(com.example.ht.membership.entity.UserMembership.STATUS_ACTIVE);
        membership.setCreateTime(now);
        membership.setUpdateTime(now);
        
        userMembershipMapper.insert(membership);

        //处理分佣
        //判断用户是否有上级

        if(user.getSuperiorUserId()>0){
            //查看分佣的金额
            BigDecimal estimated_rebate=adminPackage.getEstimatedRebate();
            Long SuperiorUserId= Long.valueOf(user.getSuperiorUserId());
            LambdaQueryWrapper<CommissionAccount> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(CommissionAccount::getUserId,SuperiorUserId);
            CommissionAccount account = commissionAccountMapper.selectOne(wrapper);
            //添加给用户分佣
            commissionAccountMapper.increaseBalance(SuperiorUserId,estimated_rebate,account.getVersion());
            log.info("会员分佣开始: userId={},estimated_rebate={},SuperiorUserId={}", SuperiorUserId,estimated_rebate,user.getSuperiorUserId());
            //添加记录
            CommissionAccountLogs Logsdis=new CommissionAccountLogs();
            Logsdis.setUserId(SuperiorUserId);
            Logsdis.setXjUserId(userId);
            Logsdis.setXjPackageId(Long.valueOf(adminPackage.getId()));
            Logsdis.setXjPackageName(adminPackage.getPackageName());
            Logsdis.setAmount(estimated_rebate);
            Logsdis.setCreateTime(LocalDateTime.now());
            Logsdis.setUpdateTime(LocalDateTime.now());
            commissionAccountLogsMapper.insert(Logsdis);
        }
        
        log.info("会员开通成功: userId={}, packageId={}, purchaseType={}, startTime={}, endTime={}",
                userId, finalPackageId, purchaseType, startTime, endTime);

        // 12. 发送权益开通通知（卡密激活无微信交易号，仅保存信箱）
        try {
            String expireTimeStr = endTime.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
            pushNotificationService.sendBenefitNotification(
                    userId,
                    null,                              // 卡密激活无微信交易号
                    adminPackage.getPackageName(),      // 商品描述
                    adminPackage.getPackageName(),      // 权益名称
                    expireTimeStr,
                    "卡密激活");
        } catch (Exception e) {
            log.warn("发送权益开通通知失败，不影响主流程: userId={}", userId, e);
        }

        // 13. 构建返回结果
        CardActivateResultDTO result = new CardActivateResultDTO();
        result.setPackageName(adminPackage.getPackageName());
        result.setStartTime(startTime);
        result.setEndTime(endTime);
        result.setValidDays(adminPackage.getValidDays());
        
        return result;
    }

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
    @Override
    public String validateCard(String cardAccount, Long packageId) {
        log.info("验证卡密: cardAccount={}, packageId={}", cardAccount, packageId);
        
        // 1. 验证卡号是否存在
        AdminCardSecret card = adminCardSecretMapper.findByCardAccount(cardAccount);
        if (card == null) {
            log.warn("卡密无效: cardAccount={}", cardAccount);
            return "卡密无效";
        }
        
        // 2. 验证卡密是否已被使用
        if (card.getIsActivated() != null && card.getIsActivated() == AdminCardSecret.ACTIVATED_YES) {
            log.warn("卡密已被使用: cardAccount={}", cardAccount);
            return "卡密已被使用";
        }
        
        // 3. 验证卡密是否已过期
        if (card.getExpireTime() != null && card.getExpireTime().isBefore(LocalDateTime.now())) {
            log.warn("卡密已过期: cardAccount={}, expireTime={}", cardAccount, card.getExpireTime());
            return "卡密已过期";
        }
        
        // 4. 验证套餐匹配
        if (!card.getPackageId().equals(packageId)) {
            // 查询卡密对应的套餐名称
            AdminPackage cardPackage = adminPackageMapper.selectById(card.getPackageId().intValue());
            String packageName = cardPackage != null ? cardPackage.getPackageName() : "未知套餐";
            log.warn("卡密套餐不匹配: cardAccount={}, cardPackageId={}, requestPackageId={}", 
                    cardAccount, card.getPackageId(), packageId);
            return "该卡密仅适用于" + packageName + "套餐";
        }
        
        log.info("卡密验证通过: cardAccount={}", cardAccount);
        return null; // 验证通过
    }

    @Override
    public List<MembershipPlanDTO> getPlansByPriceRange(Double minPrice, Double maxPrice) {
        log.info("根据价格范围查询套餐: {} - {}", minPrice, maxPrice);
        List<MembershipPlanDTO> plans = cardPackageMapper.selectPlansByPriceRange(minPrice, maxPrice);
        plans.forEach(this::parseBenefits);
        return plans;
    }

    @Override
    public MembershipPlanDTO getPlanDetail(Long packageId) {
        log.info("获取套餐详情: {}", packageId);
        MembershipPlanDTO plan = cardPackageMapper.selectPlanDetail(packageId);
        if (plan == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "套餐不存在");
        }
        parseBenefits(plan);
        return plan;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentResponseDTO purchaseMembership(Long userId, MembershipPurchaseDTO purchaseDTO, javax.servlet.http.HttpServletRequest httpRequest) {
        log.info("用户 {} 购买会员套餐 {}", userId, purchaseDTO.getPackageId());
        
        // 查询套餐信息
        CardPackage cardPackage = cardPackageMapper.selectById(purchaseDTO.getPackageId());
        if (cardPackage == null || cardPackage.getStatus() != CardPackage.STATUS_ENABLED) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "套餐不存在或已禁用");
        }
        
        // 计算总金额
        BigDecimal totalAmount = cardPackage.getPrice().multiply(BigDecimal.valueOf(purchaseDTO.getQuantity()));
        
        // 创建支付请求
        PaymentRequestDTO paymentRequest = new PaymentRequestDTO();
        paymentRequest.setOrderNo("MEMBER_" + System.currentTimeMillis() + "_" + userId);
        paymentRequest.setPayMethod(purchaseDTO.getPaymentMethod() != null ? purchaseDTO.getPaymentMethod() : "WECHAT_MP");
        paymentRequest.setScene("MINI_PROGRAM");
        paymentRequest.setAttach("MEMBERSHIP_PURCHASE:" + purchaseDTO.getPackageId());
        
        // 调用支付服务
        return payService.createPayment(userId, paymentRequest);
    }

    @Override
    public UserMembershipDTO getMembershipStatus(Long userId) {
        log.info("获取用户 {} 会员状态", userId);
        UserMembershipDTO membershipStatus = userCardMapper.selectUserMembershipStatus(userId);
        
        if (membershipStatus == null) {
            // 创建默认状态
            membershipStatus = new UserMembershipDTO();
            membershipStatus.setUserId(userId);
            membershipStatus.setIsVip(false);
            membershipStatus.setMemberLevel("普通用户");
            membershipStatus.setTotalPurchases(0);
        }
        
        return membershipStatus;
    }

    @Override
    public PageResult<MembershipCardDTO> getUserCards(Long userId, Integer page, Integer size, Integer status) {
        log.info("获取用户 {} 卡密列表，页码: {}, 大小: {}, 状态: {}", userId, page, size, status);
        
        IPage<MembershipCardDTO> pageObj = new Page<>(page, size);
        IPage<MembershipCardDTO> result = userCardMapper.selectUserCards(pageObj, userId, status);
        
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean activateCard(Long userId, CardActivateDTO activateDTO) {
        log.info("用户 {} 激活卡密: {}", userId, activateDTO.getCardNo());
        
        // 查询卡密
        UserCard userCard = userCardMapper.selectByCardNoAndPassword(
            activateDTO.getCardNo(), activateDTO.getCardPassword());
        
        if (userCard == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "卡密号或密码错误");
        }
        
        if (userCard.getStatus() != UserCard.STATUS_UNUSED) {
            throw new BusinessException(ErrorCode.CONFLICT, "卡密已被使用或已过期");
        }
        
        // 查询套餐信息
        CardPackage cardPackage = cardPackageMapper.selectById(userCard.getPackageId());
        if (cardPackage == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "套餐不存在");
        }
        
        // 计算有效期
        LocalDateTime startTime = LocalDateTime.now();
        LocalDateTime endTime = startTime.plusDays(cardPackage.getDurationDays());
        
        // 激活卡密
        int rows = userCardMapper.activateCard(userCard.getId(), userId, startTime, endTime);
        if (rows > 0) {
            // 更新用户VIP状态
            updateUserVipStatus(userId);
            log.info("用户 {} 成功激活卡密，有效期至: {}", userId, endTime);
            return true;
        }
        
        return false;
    }

    @Override
    public List<AgentPlanDTO> getAgentPlans() {
        log.info("获取代理商套餐列表");

        // 调用AgentPackageService获取代理商套餐列表
        List<AgentPackageVO> packages = agentPackageService.listEnabledAgentPackages();

        // 转换为AgentPlanDTO
        return packages.stream().map(pkg -> {
            AgentPlanDTO dto = new AgentPlanDTO();
            dto.setId(pkg.getId());
            dto.setPackageName(pkg.getPackageName());
            dto.setDescription(pkg.getDescription());
            BigDecimal salePrice = pkg.getActivityPrice() != null ? pkg.getActivityPrice() : BigDecimal.ZERO;
            dto.setPackagePrice(salePrice);
            dto.setLevel(pkg.getPackageName() != null ? Integer.valueOf(pkg.getPackageName().hashCode() % 100) : 0);
            return dto;
        }).collect(java.util.stream.Collectors.toList());
    }

    @Override
    public PaymentResponseDTO purchaseAgent(Long userId, AgentPurchaseDTO purchaseDTO, javax.servlet.http.HttpServletRequest httpRequest) {
        log.info("用户 {} 购买代理商套餐", userId);

        // 调用AgentPurchaseService购买代理商资格
        return agentPurchaseService.purchaseAgentQualification(userId, purchaseDTO.getPlanId());
    }

    @Override
    public List<MembershipCardDTO> generateCards(Long packageId, Integer quantity, Long agentId) {
        log.info("为套餐 {} 生成 {} 张卡密", packageId, quantity);
        
        CardPackage cardPackage = cardPackageMapper.selectById(packageId);
        if (cardPackage == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "套餐不存在");
        }
        
        // TODO: 批量生成卡密逻辑
        // 1. 生成唯一卡密号和密码
        // 2. 插入到数据库
        // 3. 返回生成的卡密列表
        
        throw new BusinessException(ErrorCode.NOT_FOUND, "卡密生成功能暂未实现");
    }

    @Override
    public PaymentResponseDTO renewMembership(Long userId, Long packageId) {
        log.info("用户 {} 续费会员套餐 {}", userId, packageId);
        
        MembershipPurchaseDTO purchaseDTO = new MembershipPurchaseDTO();
        purchaseDTO.setPackageId(packageId);
        purchaseDTO.setQuantity(1);

        return purchaseMembership(userId, purchaseDTO, null); // 内部调用，httpRequest传null
    }

    @Override
    public List<MembershipCardDTO> getExpiringSoonCards(Long userId) {
        log.info("获取用户 {} 即将过期的会员卡", userId);
        return userCardMapper.selectExpiringSoonCards(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer autoProcessExpiredMemberships() {
        log.info("自动处理过期会员");
        
        // 更新过期卡密状态
        int expiredCards = userCardMapper.autoExpireCards();
        
        // TODO: 更新用户VIP状态
        // 可以通过定时任务批量更新用户的VIP状态
        
        log.info("处理了 {} 张过期卡密", expiredCards);
        return expiredCards;
    }

    @Override
    public List<String> getUserBenefits(Long userId) {
        log.info("获取用户 {} 的权益列表", userId);
        
        MembershipCardDTO activeCard = userCardMapper.selectUserActiveCard(userId);
        if (activeCard == null) {
            return Arrays.asList(); // 返回空列表
        }
        
        // 解析权益JSON
        try {
            CardPackage cardPackage = cardPackageMapper.selectById(activeCard.getId());
            if (cardPackage != null && cardPackage.getBenefits() != null) {
                return objectMapper.readValue(cardPackage.getBenefits(), 
                    new TypeReference<List<String>>() {});
            }
        } catch (Exception e) {
            log.error("解析用户权益失败", e);
        }
        
        return Arrays.asList();
    }

    @Override
    public boolean hasUserBenefit(Long userId, String benefit) {
        List<String> benefits = getUserBenefits(userId);
        return benefits.contains(benefit);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateUserVipStatus(Long userId) {
        log.info("更新用户 {} VIP状态", userId);
        
        // 查询用户当前有效的会员卡
        MembershipCardDTO activeCard = userCardMapper.selectUserActiveCard(userId);
        
        User user = userMapper.selectById(userId);
        if (user == null) {
            return;
        }
        
        if (activeCard != null && activeCard.getEndTime().isAfter(LocalDateTime.now())) {
            // 有有效会员卡，设置为VIP
            user.setIsVip(1);
            user.setVipExpireTime(activeCard.getEndTime());
        } else {
            // 没有有效会员卡，取消VIP
            user.setIsVip(0);
            user.setVipExpireTime(null);
        }
        
        userMapper.updateById(user);
        log.info("用户 {} VIP状态已更新: {}, 过期时间: {}", userId, user.getIsVip(), user.getVipExpireTime());
    }

    /**
     * 解析权益JSON
     */
    private void parseBenefits(MembershipPlanDTO plan) {
        try {
            if (plan.getBenefits() == null && plan instanceof MembershipPlanDTO) {
                // 这里需要从原始数据中获取benefits字段
                // TODO: 修改Mapper查询以包含benefits字段
            }
        } catch (Exception e) {
            log.error("解析套餐权益失败", e);
        }
    }

    /**
     * 生成卡密号
     */
    private String generateCardNo() {
        Random random = new Random();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 12; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }

    /**
     * 生成卡密密码
     */
    private String generateCardPassword() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        Random random = new Random();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }

    /**
     * 获取用户当前会员信息
     *
     * @param userId 用户ID
     * @return 当前会员信息
     * @author ht
     * @date 2025-01-15
     * @update BlackJack 2026-01-15 增加从AdminPackage获取套餐等级
     * @update BlackJack 2026-01-15 修复：直接从sys_user表获取会员信息，不查询user_card表
     */
    @Override
    public com.example.ht.dto.CurrentMembershipDTO getCurrentMembership(Long userId) {
        log.info("获取用户当前会员信息, userId: {}", userId);

        try {
            // 查询用户信息
            User user = userMapper.selectById(userId);
            if (user == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
            }

            com.example.ht.dto.CurrentMembershipDTO result = new com.example.ht.dto.CurrentMembershipDTO();
            result.setUserId(userId);
            
            // 判断是否是VIP（is_vip=1 且 vip_expire_time > 当前时间）
            boolean isVip = user.getIsVip() != null && user.getIsVip() == 1 
                    && user.getVipExpireTime() != null 
                    && user.getVipExpireTime().isAfter(LocalDateTime.now());
            result.setIsVip(isVip);
            result.setExpireTime(user.getVipExpireTime());

            // 计算剩余天数
            if (isVip && user.getVipExpireTime() != null) {
                long days = java.time.temporal.ChronoUnit.DAYS.between(LocalDateTime.now(), user.getVipExpireTime());
                result.setRemainingDays(days > 0 ? (int) days : 0);
            } else {
                result.setRemainingDays(0);
            }

            if (isVip && user.getPackageId() != null) {
                // 从AdminPackage获取套餐信息和等级
                AdminPackage adminPackage = adminPackageMapper.selectById(user.getPackageId());
                if (adminPackage != null) {
                    result.setPackageId(user.getPackageId());
                    result.setPackageName(adminPackage.getPackageName());
                    result.setLevel(adminPackage.getLevel());
                } else {
                    result.setPackageName("VIP会员");
                    result.setLevel(null);
                }
            } else {
                result.setLevel(null);
                result.setPackageName("普通用户");
            }

            return result;
        } catch (Exception e) {
            log.error("获取用户会员信息失败, userId: {}", userId, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "获取会员信息失败: " + e.getMessage());
        }
    }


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
     * @update BlackJack 2026-01-13 修复订单不存在问题，在调用支付前创建OrderInfo记录
     * @update BlackJack 2026-01-14 改用PlatformPaymentService实现平台收款
     * @update BlackJack 2026-01-15 增加等级校验，禁止降级购买
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentResponseDTO PurchaseAgentsthroughWeChat(Long userId, Long packageId, String code, javax.servlet.http.HttpServletRequest httpRequest) {
        log.info("用户 {} 微信支付购买代理商套餐 {}", userId, packageId);

//        // 查询套餐信息
        AdminPackageCard adminPackage = adminPackageCardMapper.selectById(packageId.intValue());
        checkBuyAgentEnable(adminPackage, userId);

        OrderInfo orderInfo = createAgentOrder(adminPackage, userId);

        log.info("创建代理商套餐购买订单记录成功: orderNo={}, packageId={}, price={}",
                orderInfo.getOrderNo(), packageId, orderInfo.getTotalAmount());

        // 获取客户端IP
        String clientIp = getClientIp(httpRequest);

        // 构建平台支付请求
        PlatformPaymentRequest platformRequest = PlatformPaymentRequest.builder()
                .userId(userId)
                .bizOrderNo(orderInfo.getOrderNo())
                .amount(orderInfo.getTotalAmount())
                .orderType(OrderType.AGENT.name())
                .subject("代理商套餐购买-" + adminPackage.getPackageName())
                .clientIp(clientIp)
                .payerWxCode(code)
                .build();

        // 调用平台支付服务
        return platformPaymentService.createPlatformPayment(platformRequest);
    }

    private OrderInfo createAgentOrder(AdminPackageCard adminPackage, Long userId) {
        // 计算实际支付价格（统一以 activityPrice 为准，忽略活动时间）
        BigDecimal payPrice = AgentPriceUtil.requireActivityPrice(adminPackage, "代理商套餐购买");

        // 生成订单号
        String orderNo = "AGENT_" + System.currentTimeMillis() + "_" + userId;

        // 创建代理商套餐购买订单记录
        OrderInfo orderInfo = new OrderInfo();
        orderInfo.setOrderNo(orderNo);
        orderInfo.setOrderType(OrderType.AGENT.getCode());  // 3=代理商订单
        orderInfo.setUserId(userId);
        orderInfo.setSellerId(0L);  // 平台订单，无卖家
        orderInfo.setProductId(adminPackage.getId());  // 套餐ID
        orderInfo.setProductName(adminPackage.getPackageName());
        orderInfo.setProductImage(adminPackage.getPackageImage());  // 代理商套餐图片
        orderInfo.setQuantity(1);
        orderInfo.setUnitPrice(payPrice);
        orderInfo.setTotalAmount(payPrice);
        orderInfo.setOrderStatus(0);  // 待付款
        orderInfo.setPayStatus(0);    // 未支付
        orderInfo.setCreateTime(LocalDateTime.now());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfo.setDeleted(0);
        orderInfoMapper.insert(orderInfo);
        return orderInfo;
    }

    private void checkBuyAgentEnable(AdminPackageCard adminPackage, Long userId) {
        if (adminPackage == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "套餐不存在");
        }
        // 允许重复购买同一套餐，有效期延长，卡密数量增加
        // 降级校验：先比等级，同级比价格
        UserAgent existingAgent = userAgentMapper.selectOne(
                new LambdaQueryWrapper<UserAgent>()
                        .eq(UserAgent::getUserId, userId)
                        .eq(UserAgent::getStatus, UserAgent.STATUS_ENABLED)
        );
        if (existingAgent != null) {
            // 检查代理商资格是否未过期
            boolean notExpired = existingAgent.getExpireTime() == null
                    || existingAgent.getExpireTime().isAfter(LocalDateTime.now());
            if (notExpired) {
                AdminPackageCard currentPkg = adminPackageCardMapper.selectById(existingAgent.getAgentPackageId());
                if (currentPkg != null) {
                    int currentLevel = currentPkg.getAgentLevel() != null ? currentPkg.getAgentLevel() : 99;
                    int targetLevel = adminPackage.getAgentLevel() != null ? adminPackage.getAgentLevel() : 99;
                    if (targetLevel > currentLevel) {
                        // 等级降级（数字大=等级低）
                        throw new BusinessException(ErrorCode.BAD_REQUEST, "不能购买低于当前等级套餐，请于套餐过期后购买");
                    } else if (targetLevel == currentLevel) {
                        // 同级比价格
                        BigDecimal currentPrice = AgentPriceUtil.activityPriceOrZero(currentPkg);
                        BigDecimal targetPrice = AgentPriceUtil.activityPriceOrZero(adminPackage);
                        if (targetPrice.compareTo(currentPrice) < 0) {
                            throw new BusinessException(ErrorCode.BAD_REQUEST, "不能购买低于当前等级套餐，请于套餐过期后购买");
                        }
                    }
                    // targetLevel < currentLevel: 升级，允许
                }
            }
        }
    }

    /**
     * 微信虚拟支付购买代理商套餐（小程序端）
     * 创建支付订单，支付成功后自动开通代理商套餐
     *
     * @param userId 用户ID
     * @param packageId 套餐ID
     * @param code 微信登录凭证
     * @param userIp 用户IP
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public VirtualPayResponseDto purchaseAgentByWechatVirtualPay(Long userId, Long packageId, String code, String userIp) throws Exception {
        log.info("用户 {} 微信支付购买代理商套餐 {}", userId, packageId);

//        // 查询套餐信息
        AdminPackageCard adminPackage = adminPackageCardMapper.selectById(packageId.intValue());
        checkBuyAgentEnable(adminPackage, userId);
        OrderInfo orderInfo = createAgentOrder(adminPackage, userId);

        // 同步创建支付订单
        PaymentOrder paymentOrder = new PaymentOrder();
        paymentOrder.setBizOrderNo(orderInfo.getOrderNo());
        paymentOrder.setUserId(userId);
        paymentOrder.setPayMethod("WECHAT_VIRTUAL_PAY");
        paymentOrder.setPayType("WECHAT");
        paymentOrder.setPayScene("MINI_PROGRAM");
        // 格式化时间戳为LocalDateTime
        paymentOrder.setCreateTime(LocalDateTime.now());
        paymentOrder.setPayStatus(PaymentStatus.PENDING.getCode());
        paymentOrder.setPaymentAmount(orderInfo.getTotalAmount());
        paymentOrder.setCurrency("CNY");
        paymentOrder.setClientIp(userIp);
        String payOrderNo = "PAY" + System.currentTimeMillis() + IdUtil.randomUUID().substring(0, 8);
        paymentOrder.setPayOrderNo(payOrderNo);
        paymentOrderMapper.insert(paymentOrder);

        // 调用虚拟支付服务创建支付响应
        VirtualPayResponseDto payResponse = virtualPaymentService.createPayResponse(orderInfo.getOrderNo(),
                orderInfo.getUnitPrice(),
                orderInfo.getUnitPrice(),
                1,
                adminPackage.getMpProductId(), code, OrderType.AGENT.getName());
        return payResponse;
    }



    /**
     * 获取代理商的卡密列表
     * @param userId 用户ID
     * @param page 页码
     * @param size 页大小
     * @param status 状态筛选
     * @return
     */
    @Override
    public PageResult<AdminCardSecretDTO> getAgentCards(Long userId, Long isActivated, Integer page, Integer size, Integer status, Integer cardType) {
        log.info("获取用户 {} 卡密列表，页码: {}, 大小: {}, 状态: {}, 卡密类型: {}", userId, page, size, status, cardType);

        IPage<AdminCardSecretDTO> pageObj = new Page<>(page, size);
        IPage<AdminCardSecretDTO> result = adminCardSecretMapper.selectUserCards(pageObj, userId, isActivated, cardType);
        if (result != null && result.getRecords() != null) {
            for (AdminCardSecretDTO dto : result.getRecords()) {
                String avatar = dto.getActivatedAvatar();
                if (StringUtils.hasText(avatar)) {
                    dto.setActivatedAvatar(normalizeAvatarUrl(avatar));
                }
            }
        }
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }

    private String normalizeAvatarUrl(String value) {
        if (!StringUtils.hasText(value)) return null;
        String v = value.trim();
        if (v.startsWith("http://") || v.startsWith("https://")) return v;

        String baseDomain = systemConfigService != null ? systemConfigService.getBaseDomain() : "";
        String fileBaseUrl = systemConfigService != null ? systemConfigService.getFileBaseUrl() : "";

        if (v.startsWith("/api/files/") || v.startsWith("/files/") || v.startsWith("/file/")) {
            return StringUtils.hasText(baseDomain) ? baseDomain + v : v;
        }

        String clean = v.replaceFirst("^/uploads/", "");
        if (clean.startsWith("api/files/") || clean.startsWith("files/") || clean.startsWith("file/")) {
            String withSlash = "/" + clean;
            return StringUtils.hasText(baseDomain) ? baseDomain + withSlash : withSlash;
        }

        if (StringUtils.hasText(fileBaseUrl)) {
            return fileBaseUrl.endsWith("/") ? fileBaseUrl + clean : fileBaseUrl + "/" + clean;
        }
        return clean;
    }

    /**
     * 获取用户当前生效的批发折扣率
     * - 有生效代理商套餐：返回 admin_package_card.discount_rate
     * - 无生效套餐或已过期：返回 BigDecimal.ONE（即不打折）
     */
    public BigDecimal getUserDiscountRate(Long userId) {
        UserAgent agent = userAgentMapper.selectByUserId(userId);
        if (agent == null) {
            log.info("getUserDiscountRate: userId={}, agent为null, 返回1", userId);
            return BigDecimal.ONE;
        }
        if (agent.getStatus() != UserAgent.STATUS_ENABLED) {
            log.info("getUserDiscountRate: userId={}, agent状态不是ENABLED({}), 返回1", userId, agent.getStatus());
            return BigDecimal.ONE;
        }
        if (agent.getExpireTime() != null && agent.getExpireTime().isBefore(LocalDateTime.now())) {
            log.info("getUserDiscountRate: userId={}, agent已过期({}), 返回1", userId, agent.getExpireTime());
            return BigDecimal.ONE;
        }

        // 先尝试 user_agent.agent_package_id
        AdminPackageCard pkg = adminPackageCardMapper.selectById(agent.getAgentPackageId());

        // 如果套餐不存在（可能已被删除），从 admin_member_agent_card 查找用户最新关联的有效套餐
        if (pkg == null) {
            log.info("getUserDiscountRate: userId={}, agentPackageId={} 对应套餐不存在, 尝试从admin_member_agent_card查找", userId, agent.getAgentPackageId());
            LambdaQueryWrapper<AdminMemberAgentCard> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(AdminMemberAgentCard::getMemberId, userId)
                   .orderByDesc(AdminMemberAgentCard::getCreateTime);
            List<AdminMemberAgentCard> agentCards = adminMemberAgentCardMapper.selectList(wrapper);
            for (AdminMemberAgentCard card : agentCards) {
                AdminPackageCard candidatePkg = adminPackageCardMapper.selectById(card.getAgentId());
                if (candidatePkg != null && candidatePkg.getDiscountRate() != null) {
                    pkg = candidatePkg;
                    // 同步更新 user_agent 的 agentPackageId
                    agent.setAgentPackageId(candidatePkg.getId().longValue());
                    userAgentMapper.updateById(agent);
                    log.info("getUserDiscountRate: userId={}, 从admin_member_agent_card找到有效套餐, 更新agentPackageId={}",
                            userId, candidatePkg.getId());
                    break;
                }
            }
        }

        if (pkg == null || pkg.getDiscountRate() == null) {
            log.info("getUserDiscountRate: userId={}, 未找到有效折扣率, 返回1", userId);
            return BigDecimal.ONE;
        }
        log.info("getUserDiscountRate: userId={}, 返回折扣率={}", userId, pkg.getDiscountRate());
        return pkg.getDiscountRate();
    }

    /**
     * 获取用户的代理商套餐列表 计算总卡密和已激活的卡密
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserAgentDisDTO getUserAgentDis(Long userId) {
        log.info("用户 {} ", userId);
        UserAgentDisDTO result = new UserAgentDisDTO();
        //获取用户的昵称
        User user = userMapper.selectById(userId);
        // ★ 统计卡密数量改用 currentOwnerId，与 /agent/cards 列表查询保持一致
        //获取用户的卡密总数
        LambdaQueryWrapper<AdminCardSecret> totalWrapper = new LambdaQueryWrapper<>();
        totalWrapper.eq(AdminCardSecret::getCurrentOwnerId, userId)
                    .eq(AdminCardSecret::getDeleted, 0);
        Long ZUserNums = adminCardSecretMapper.selectCount(totalWrapper);
        //获取用户已激活的卡密数量
        LambdaQueryWrapper<AdminCardSecret> activateWrapper = new LambdaQueryWrapper<>();
        activateWrapper.eq(AdminCardSecret::getCurrentOwnerId, userId)
                       .eq(AdminCardSecret::getDeleted, 0)
                       .eq(AdminCardSecret::getIsActivated, 1);
        Long ActivateNums = adminCardSecretMapper.selectCount(activateWrapper);
        //未激活的卡密数量
        LambdaQueryWrapper<AdminCardSecret> inactiveWrapper = new LambdaQueryWrapper<>();
        inactiveWrapper.eq(AdminCardSecret::getCurrentOwnerId, userId)
                       .eq(AdminCardSecret::getDeleted, 0)
                       .eq(AdminCardSecret::getIsActivated, 0);
        Long InactiveNums = adminCardSecretMapper.selectCount(inactiveWrapper);

        //获取用户的套餐列表
        LambdaQueryWrapper<AdminMemberAgentCard> wrapperAgentCard = new LambdaQueryWrapper<>();
        wrapperAgentCard.eq(AdminMemberAgentCard::getMemberId,userId);
        List<AdminMemberAgentCard> card_list = adminMemberAgentCardMapper.selectList(wrapperAgentCard);

        result.setName(user.getUsername());
        result.setZ_nums(ZUserNums);
        result.setActivate_nums(ActivateNums);
        result.setInactiveNums(InactiveNums);
        result.setCard_list(card_list);
        result.setDiscountRate(getUserDiscountRate(userId));

        return result;
    }

    /**
     * 套餐信息列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<AdminPackage> getPackagelist(){
        LambdaQueryWrapper<AdminPackage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AdminPackage::getStatus,1)
               .orderByAsc(AdminPackage::getLevel)
               .orderByAsc(AdminPackage::getId);
        List<AdminPackage>  packages = adminPackageMapper.selectList(wrapper);
        return  packages;
    }


    /**
     * 微信支付单独购买卡密
     * 创建支付订单，支付成功后自动开通会员
     *
     * @param userId 用户ID
     * @param packageId 套餐ID
     * @param quantity 数量
     * @param httpRequest HTTP请求
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-12
     * @update BlackJack 2026-01-13 修复订单不存在问题，在调用支付前创建OrderInfo记录
     * @update BlackJack 2026-01-14 改用PlatformPaymentService实现平台收款
     * @update BlackJack 2026-01-15 增加等级校验，禁止降级购买
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentResponseDTO PurchaseAgentsthroughWeChatalone(Long userId, Long packageId,Integer quantity , String code, javax.servlet.http.HttpServletRequest httpRequest) {
        AdminPackage adminPackage = adminPackageMapper.selectById(packageId.intValue());
        if (adminPackage == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "套餐不存在");
        }
        BigDecimal originalPrice = adminPackage.getPrice();
        BigDecimal discountRate = getUserDiscountRate(userId);
        BigDecimal unitPrice = originalPrice.multiply(discountRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
        log.info("批发会员卡密定价: userId={}, 原价={}, 折扣率={}, 折后单价={}, 数量={}, 总价={}",
                userId, originalPrice, discountRate, unitPrice, quantity, totalAmount);
        // 生成订单号
        String orderNo = "AGENT_" + System.currentTimeMillis() + "_" + userId;
        // 创建卡密购买订单记录
        OrderInfo orderInfo = new OrderInfo();
        orderInfo.setOrderNo(orderNo);
        orderInfo.setOrderType(OrderType.CARD_PURCHASE.getCode());  // 4=卡密购买订单
        orderInfo.setUserId(userId);
        orderInfo.setSellerId(0L);  // 平台订单，无卖家
        orderInfo.setProductId(packageId);  // 套餐ID
        orderInfo.setProductName(adminPackage.getPackageName());
        orderInfo.setProductImage(resolvePackageIconUrl(adminPackage.getIconDocId()));  // 解析套餐图标URL
        orderInfo.setQuantity(quantity);
        orderInfo.setUnitPrice(unitPrice);
        orderInfo.setTotalAmount(totalAmount);
        orderInfo.setOrderStatus(0);  // 待付款
        orderInfo.setPayStatus(0);    // 未支付
        orderInfo.setCreateTime(LocalDateTime.now());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfo.setDeleted(0);
        orderInfoMapper.insert(orderInfo);

        // 获取客户端IP
        String clientIp = null;
        if (httpRequest != null) {
            clientIp = getClientIp(httpRequest);
        }

        // 构建平台支付请求
        PlatformPaymentRequest platformRequest = PlatformPaymentRequest.builder()
                .userId(userId)
                .bizOrderNo(orderNo)
                .amount(totalAmount)
                .orderType(OrderType.CARD_PURCHASE.name())
                .subject("会员卡密购买-" + adminPackage.getPackageName() + " x" + quantity)
                .clientIp(clientIp)
                .payerWxCode(code)
                .build();

        // 调用平台支付服务
        return platformPaymentService.createPlatformPayment(platformRequest);
    }

    /**
     * 微信虚拟支付单独购买卡密（小程序端）
     *
     * @param userId 用户ID
     * @param packageId 卡密套餐ID
     * @param code 微信登录凭证
     * @param userIp 用户IP
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public VirtualPayResponseDto purchaseAgensthroughByWechatVirtualPayAlone(Long userId, Long packageId, Integer quantity, String code, String userIp) throws Exception {
        AdminPackage adminPackage = adminPackageMapper.selectById(packageId.intValue());
        if (adminPackage == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "套餐不存在");
        }
        BigDecimal originalPrice = adminPackage.getPrice();
        BigDecimal discountRate = getUserDiscountRate(userId);
        BigDecimal unitPrice = originalPrice.multiply(discountRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
        log.info("批发会员卡密定价: userId={}, 原价={}, 折扣率={}, 折后单价={}, 数量={}, 总价={}",
                userId, originalPrice, discountRate, unitPrice, quantity, totalAmount);
        // 生成订单号
        String orderNo = "AGENT_" + System.currentTimeMillis() + "_" + userId;
        // 创建卡密购买订单记录
        OrderInfo orderInfo = new OrderInfo();
        orderInfo.setOrderNo(orderNo);
        orderInfo.setOrderType(OrderType.CARD_PURCHASE.getCode());  // 4=卡密购买订单
        orderInfo.setUserId(userId);
        orderInfo.setSellerId(0L);  // 平台订单，无卖家
        orderInfo.setProductId(packageId);  // 套餐ID
        orderInfo.setProductName(adminPackage.getPackageName());
        orderInfo.setProductImage(resolvePackageIconUrl(adminPackage.getIconDocId()));  // 解析套餐图标URL
        orderInfo.setQuantity(quantity);
        orderInfo.setUnitPrice(unitPrice);
        orderInfo.setTotalAmount(totalAmount);
        orderInfo.setOrderStatus(0);  // 待付款
        orderInfo.setPayStatus(0);    // 未支付
        orderInfo.setCreateTime(LocalDateTime.now());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfo.setDeleted(0);
        orderInfoMapper.insert(orderInfo);

        // 同步创建支付订单
        PaymentOrder paymentOrder = new PaymentOrder();
        paymentOrder.setBizOrderNo(orderInfo.getOrderNo());
        paymentOrder.setUserId(userId);
        paymentOrder.setPayMethod("WECHAT_VIRTUAL_PAY");
        paymentOrder.setPayType("WECHAT");
        paymentOrder.setPayScene("MINI_PROGRAM");
        // 格式化时间戳为LocalDateTime
        paymentOrder.setCreateTime(LocalDateTime.now());
        paymentOrder.setPayStatus(PaymentStatus.PENDING.getCode());
        paymentOrder.setPaymentAmount(orderInfo.getTotalAmount());
        paymentOrder.setCurrency("CNY");
        paymentOrder.setClientIp(userIp);
        String payOrderNo = "PAY" + System.currentTimeMillis() + IdUtil.randomUUID().substring(0, 8);
        paymentOrder.setPayOrderNo(payOrderNo);
        paymentOrderMapper.insert(paymentOrder);

        // 调用虚拟支付服务创建支付响应
        VirtualPayResponseDto payResponse = virtualPaymentService.createPayResponse(orderNo,
                originalPrice,
                unitPrice,
                quantity,
                adminPackage.getMpProductId(), code, OrderType.CARD_PURCHASE.name());
        return payResponse;
    }


    /**
     * 微信支付购买代理商卡密
     * 代理商付费购买代理商卡密（用于分发给下级用户激活代理商资格）
     *
     * @param userId 用户ID
     * @param agentPackageId 代理商套餐ID
     * @param quantity 购买数量
     * @param httpRequest HTTP请求
     * @return 支付响应
     * @author BlackJack
     * @date 2026-02-15
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentResponseDTO purchaseAgentCardByWechat(Long userId, Long agentPackageId, Integer quantity, String code, javax.servlet.http.HttpServletRequest httpRequest) {
        log.info("用户 {} 微信支付购买代理商卡密，代理商套餐ID: {}, 数量: {}", userId, agentPackageId, quantity);

        // 1. 查询代理商套餐信息
        AdminPackageCard agentPackage = adminPackageCardMapper.selectById(agentPackageId.intValue());
        if (agentPackage == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "代理商套餐不存在");
        }

        // 2. 计算总价（应用折扣）
        BigDecimal originalPrice = AgentPriceUtil.requireActivityPrice(agentPackage, "代理商卡密购买");
        BigDecimal discountRate = getUserDiscountRate(userId);
        BigDecimal unitPrice = originalPrice.multiply(discountRate)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = unitPrice.multiply(BigDecimal.valueOf(quantity))
                .setScale(2, RoundingMode.HALF_UP);

        log.info("批发代理商卡密定价: userId={}, 原价={}, 折扣率={}, 折后单价={}, 数量={}, 总价={}",
                userId, originalPrice, discountRate, unitPrice, quantity, totalAmount);

        // 3. 生成订单号
        String orderNo = "AGENT_CARD_" + System.currentTimeMillis() + "_" + userId;

        // 4. 创建订单记录
        OrderInfo orderInfo = new OrderInfo();
        orderInfo.setOrderNo(orderNo);
        orderInfo.setOrderType(OrderType.AGENT_CARD_PURCHASE.getCode());  // 5=代理商卡密购买订单
        orderInfo.setUserId(userId);
        orderInfo.setSellerId(0L);
        orderInfo.setProductId(agentPackage.getId());
        orderInfo.setProductName(agentPackage.getPackageName());
        orderInfo.setProductImage(agentPackage.getPackageImage());  // 代理商套餐图片
        orderInfo.setQuantity(quantity);
        orderInfo.setUnitPrice(unitPrice);
        orderInfo.setTotalAmount(totalAmount);
        orderInfo.setOrderStatus(0);
        orderInfo.setPayStatus(0);
        orderInfo.setCreateTime(LocalDateTime.now());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfo.setDeleted(0);
        orderInfoMapper.insert(orderInfo);

        log.info("创建代理商卡密购买订单成功: orderNo={}, agentPackageId={}, quantity={}, totalAmount={}",
                orderInfo.getOrderNo(), agentPackageId, quantity, orderInfo.getTotalAmount());

        // 5. 获取客户端IP
        String clientIp = null;
        if (httpRequest != null) {
            clientIp = getClientIp(httpRequest);
        }

        // 6. 构建平台支付请求
        PlatformPaymentRequest platformRequest = PlatformPaymentRequest.builder()
                .userId(userId)
                .bizOrderNo(orderInfo.getOrderNo())
                .amount(orderInfo.getTotalAmount())
                .orderType(OrderType.AGENT_CARD_PURCHASE.name())
                .subject("代理商卡密购买-" + agentPackage.getPackageName() + " x" + quantity)
                .clientIp(clientIp)
                .payerWxCode(code)
                .build();

        return platformPaymentService.createPlatformPayment(platformRequest);
    }

    /**
     * 微信虚拟支付购买卡密（小程序端）
     * 创建支付订单，支付成功后自动开通卡密权限
     *
     * @param userId 用户ID
     * @param packageId 卡密套餐ID
     * @param code 微信登录凭证
     * @param userIp 用户IP
     * @return 支付响应（包含调起微信支付所需参数）
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public VirtualPayResponseDto purchaseAgentCardByWechatVirtualPay(Long userId, Long packageId, Integer quantity, String code, String userIp) throws Exception {
        // 1. 查询代理商套餐信息
        AdminPackageCard agentPackage = adminPackageCardMapper.selectById(packageId);
        if (agentPackage == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "代理商套餐不存在");
        }

        // 2. 计算总价（应用折扣）
        BigDecimal originalPrice = AgentPriceUtil.requireActivityPrice(agentPackage, "代理商卡密购买");
        BigDecimal discountRate = getUserDiscountRate(userId);
        BigDecimal unitPrice = originalPrice.multiply(discountRate)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = unitPrice.multiply(BigDecimal.valueOf(quantity))
                .setScale(2, RoundingMode.HALF_UP);

        log.info("批发代理商卡密定价: userId={}, 原价={}, 折扣率={}, 折后单价={}, 数量={}, 总价={}",
                userId, originalPrice, discountRate, unitPrice, quantity, totalAmount);

        // 3. 生成订单号
        String orderNo = "AGENT_CARD_" + System.currentTimeMillis() + "_" + userId;

        // 4. 创建订单记录
        OrderInfo orderInfo = new OrderInfo();
        orderInfo.setOrderNo(orderNo);
        orderInfo.setOrderType(OrderType.AGENT_CARD_PURCHASE.getCode());  // 5=代理商卡密购买订单
        orderInfo.setUserId(userId);
        orderInfo.setSellerId(0L);
        orderInfo.setProductId(agentPackage.getId());
        orderInfo.setProductName(agentPackage.getPackageName());
        orderInfo.setProductImage(agentPackage.getPackageImage());  // 代理商套餐图片
        orderInfo.setQuantity(quantity);
        orderInfo.setUnitPrice(unitPrice);
        orderInfo.setTotalAmount(totalAmount);
        orderInfo.setOrderStatus(0);
        orderInfo.setPayStatus(0);
        orderInfo.setCreateTime(LocalDateTime.now());
        orderInfo.setUpdateTime(LocalDateTime.now());
        orderInfo.setDeleted(0);
        orderInfoMapper.insert(orderInfo);

        // 同步创建支付订单
        PaymentOrder paymentOrder = new PaymentOrder();
        paymentOrder.setBizOrderNo(orderInfo.getOrderNo());
        paymentOrder.setUserId(userId);
        paymentOrder.setPayMethod("WECHAT_VIRTUAL_PAY");
        paymentOrder.setPayType("WECHAT");
        paymentOrder.setPayScene("MINI_PROGRAM");
        // 格式化时间戳为LocalDateTime
        paymentOrder.setCreateTime(LocalDateTime.now());
        paymentOrder.setPayStatus(PaymentStatus.PENDING.getCode());
        paymentOrder.setPaymentAmount(orderInfo.getTotalAmount());
        paymentOrder.setCurrency("CNY");
        paymentOrder.setClientIp(userIp);
        String payOrderNo = "PAY" + System.currentTimeMillis() + IdUtil.randomUUID().substring(0, 8);
        paymentOrder.setPayOrderNo(payOrderNo);
        paymentOrderMapper.insert(paymentOrder);

        // 调用虚拟支付服务创建支付响应
        VirtualPayResponseDto payResponse = virtualPaymentService.createPayResponse(orderNo,
                originalPrice,
                unitPrice,
                quantity,
                agentPackage.getMpProductId(), code, OrderType.AGENT_CARD_PURCHASE.name());
        return payResponse;
    }



    /**
     * 生成代理商卡密卡号（AGENT前缀）
     *
     * @param existingAccounts 已存在的卡号集合
     * @return 唯一卡号
     * @author BlackJack
     * @date 2026-02-15
     */
    private String generateAgentCardAccount(Set<String> existingAccounts) {
        String cardAccount;
        do {
            cardAccount = "wwy" + String.valueOf(System.currentTimeMillis()).substring(5) + RandomUtil.randomNumbers(6);
        } while (existingAccounts.contains(cardAccount));
        existingAccounts.add(cardAccount);
        return cardAccount;
    }



    /**
     * 生成唯一卡号
     *
     * @param existingAccounts 已存在的卡号集合
     * @return 唯一卡号
     * @author BlackJack
     * @date 2026-01-12
     */
    private String generateUniqueCardAccount(Set<String> existingAccounts){
        String cardAccount;
        do {
            // 生成卡号：KM + 时间戳后8位 + 6位随机数
            cardAccount = "KM" + String.valueOf(System.currentTimeMillis()).substring(5) + RandomUtil.randomNumbers(6);
        } while (existingAccounts.contains(cardAccount));

        existingAccounts.add(cardAccount);
        return cardAccount;
    }

    /**
     * 解析套餐图标URL
     * 通过iconDocId从SysDoc中获取图片访问地址
     */
    private String resolvePackageIconUrl(Long iconDocId) {
        if (iconDocId == null || sysDocService == null) {
            return null;
        }
        try {
            SysDoc doc = sysDocService.getById(iconDocId);
            if (doc != null) {
                return sysDocService.resolveAccessUrl(doc);
            }
        } catch (Exception e) {
            log.warn("解析套餐图标URL失败, iconDocId={}: {}", iconDocId, e.getMessage());
        }
        return null;
    }

}
