package com.example.ht.newdata.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.entity.OrderInfo;
import com.example.ht.mapper.OrderInfoMapper;
import com.example.ht.newdata.entity.*;
import com.example.ht.newdata.entity.vo.AdminPackageCardVO;
import com.example.ht.newdata.mapper.AdminPackageCardMapper;
import com.example.ht.newdata.service.AdminCardSecretService;
import com.example.ht.newdata.service.AdminMemberAgentCardService;
import com.example.ht.newdata.service.AdminPackageCardService;
import com.example.ht.common.PageResult;
import com.example.ht.membership.util.AgentPriceUtil;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import com.example.ht.payment.entity.PaymentOrder;
import com.example.ht.payment.enums.PaymentStatus;
import com.example.ht.payment.mapper.PaymentOrderMapper;
import com.example.ht.payment.service.VirtualPaymentService;
import com.example.ht.storage.entity.StoragePackage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/**
 * 套餐卡密关联表Service实现类
 */
@Slf4j
@Service
public class AdminPackageCardServiceImpl extends ServiceImpl<AdminPackageCardMapper, AdminPackageCard> implements AdminPackageCardService {

    @Autowired
    private AdminMemberAgentCardService adminMemberAgentCardService;
    @Autowired
    private AdminCardSecretService adminCardSecretService;
    @Autowired
    private VirtualPaymentService virtualPaymentService;
    @Autowired
    private OrderInfoMapper orderInfoMapper;
    @Autowired
    private PaymentOrderMapper paymentOrderMapper;
    @Autowired
    private AdminPackageCardMapper adminPackageCardMapper;

    @Override
    public PageResult<AdminPackageCard> getPackageCardList(Integer page, Integer pageSize, Integer status) {
        log.info("查询套餐卡密关联列表，页码：{}，每页数量：{}，状态：{}", page, pageSize, status);
        
        LambdaQueryWrapper<AdminPackageCard> queryWrapper = new LambdaQueryWrapper<>();
        if (status != null) {
            queryWrapper.eq(AdminPackageCard::getStatus, status);
        }
        queryWrapper.orderByDesc(AdminPackageCard::getUpdateTime);
        
        IPage<AdminPackageCard> pageResult = this.page(new Page<>(page, pageSize), queryWrapper);
        
        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), pageResult.getSize(), pageResult.getCurrent());
    }

    @Override
    public List<AdminPackageCard> getByStatus(Integer status) {
        log.info("根据状态查询套餐卡密关联列表，状态：{}", status);
        return baseMapper.findByStatus(status);
    }

    @Override
    public AdminPackageCard getByPackageName(String packageName) {
        log.info("根据套餐名称查询套餐卡密关联，套餐名称：{}", packageName);
        if (!StringUtils.hasText(packageName)) {
            return null;
        }
        return baseMapper.findByPackageName(packageName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean addPackageCard(AdminPackageCard packageCard) {
        log.info("添加套餐卡密关联，套餐名称：{}", packageCard.getPackageName());
        // 验证套餐名称是否已存在
        AdminPackageCard existing = baseMapper.findByPackageName(packageCard.getPackageName());
        if (existing != null) {
            log.warn("套餐名称已存在，套餐名称：{}", packageCard.getPackageName());
            return false;
        }
        return this.save(packageCard);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean addPackageCardData(AdminPackageCardData packageCard) {
        boolean success = true;
        log.info("添加套餐卡密关联，套餐名称：{}", packageCard.getAdminPackageCardList().size());
        log.info("添加套餐卡密关联，套餐名称：{}", packageCard.getAdminMemberAgentCardList().size());
        if (packageCard!= null){
            success = false;
            return success;
        }
        if(packageCard.getAdminPackageCardList().size()>0){
            for (AdminPackageCard adminPackageCard : packageCard.getAdminPackageCardList()) {
                if (!this.saveOrUpdate(adminPackageCard)) {
                    log.warn("添加套餐卡密关联失败，套餐名称：{}", adminPackageCard.getPackageName());
                    success = false;
                    return success;
                }
                if(packageCard.getAdminMemberAgentCardList().size()>0){
                    for (AdminMemberAgentCard adminMemberAgentCard : packageCard.getAdminMemberAgentCardList()) {
                        adminMemberAgentCard.setAgentId(adminPackageCard.getId());
                        if (!adminMemberAgentCardService.saveOrUpdate(adminMemberAgentCard)) {
                            log.warn("添加会员代理卡密关联失败，会员ID：{}", adminMemberAgentCard.getMemberId());
                            success = false;
                            return success;
                        }
                        if(adminMemberAgentCard.getCardCount() > 0){
                            for (Integer i = 0; i < adminMemberAgentCard.getCardCount(); i++) {
                                AdminCardSecret adminCardSecret = new AdminCardSecret();
                                adminCardSecret.setMemberId(adminMemberAgentCard.getMemberId());
                                adminCardSecret.setAgentId(adminMemberAgentCard.getAgentId());
                                adminCardSecret.setPackageId(adminMemberAgentCard.getMemberId());
                                String randomString3 = "wwy" + RandomUtil.randomString("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789", 10);
                                String randomString1 = RandomUtil.randomString(10);
                                adminCardSecret.setCardAccount(randomString3);
                                adminCardSecret.setCardPassword(randomString1);
                                if (!adminCardSecretService.saveOrUpdate(adminCardSecret)) {
                                    log.warn("添加会员代理卡密关联失败，会员ID：{}", adminMemberAgentCard.getMemberId());
                                    success = false;
                                    return success;
                                }
                            }
                        }

                    }

                }
            }
        }
        return success;
    }

    /*@Override
    @Transactional(rollbackFor = Exception.class)
    public boolean savePackages(AdminPackageCardData packageCardData) {
        AtomicBoolean success = new AtomicBoolean(true);
        if(packageCardData.getPackages() == null || packageCardData.getPackages().size() == 0){
            success.set(false);
            return success.get();
        }
        packageCardData.getPackages().forEach(packageItem -> {
            // 根据ID判断是新增还是更新
            if (packageItem.getId() == null) {
                // 新增
                AdminPackageCard adminPackageCard = new AdminPackageCard();
                adminPackageCard.setPackageName(packageItem.getName());
                adminPackageCard.setPackagePrice(packageItem.getPrice());
                adminPackageCard.setCardCount(packageItem.getCardCount());
                adminPackageCard.setDescription(packageItem.getDescription());
                adminPackageCard.setStatus(packageItem.getStatus());
                if(!this.save(adminPackageCard)){
                    success.set(false);
                }
                Map<String, Object> membershipCards = packageItem.getMembershipCards();
                if (membershipCards != null) {
                    membershipCards.forEach((membershipId, cardCount) -> {
                        int parsed = Integer.parseInt(cardCount.toString());
                        AdminMemberAgentCard adminMemberAgentCard = new AdminMemberAgentCard();
                        adminMemberAgentCard.setMemberId(Integer.parseInt(membershipId));
                        adminMemberAgentCard.setAgentId(adminPackageCard.getId());
                        adminMemberAgentCard.setCardCount(parsed);
                        if(!adminMemberAgentCardService.save(adminMemberAgentCard)){
                            success.set(false);
                        }
                        if(parsed!=0){
                            for (int i = 0; i < parsed; i++) {
                                AdminCardSecret adminCardSecret = new AdminCardSecret();
                                adminCardSecret.setMemberId(adminMemberAgentCard.getMemberId());
                                adminCardSecret.setAgentId(adminMemberAgentCard.getAgentId());
                                String randomString3 = "wwy" + RandomUtil.randomString("abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789", 10);
                                String randomString1 = RandomUtil.randomString(10);
                                adminCardSecret.setCardAccount(randomString3);
                                adminCardSecret.setCardPassword(randomString1);
                                if (!adminCardSecretService.saveOrUpdate(adminCardSecret)) {
                                    log.warn("添加会员代理卡密关联失败，会员ID：{}", adminMemberAgentCard.getMemberId());
                                    success.set(false);
                                }
                            }
                        }
                    });
                }
            } else {
                // 更新
              AdminPackageCard adminPackageCard = new AdminPackageCard();
              adminPackageCard.setPackageName(packageItem.getName());
              adminPackageCard.setPackagePrice(packageItem.getPrice());
              adminPackageCard.setCardCount(packageItem.getCardCount());
              adminPackageCard.setDescription(packageItem.getDescription());
              adminPackageCard.setStatus(packageItem.getStatus());
              if(!this.updateById(adminPackageCard)){
                  success.set(false);
              }
              Map<String, Object> membershipCards = packageItem.getMembershipCards();
              if (membershipCards != null) {
                  membershipCards.forEach((membershipId, cardCount) -> {
                      int parsed = Integer.parseInt(cardCount.toString());
                      AdminMemberAgentCard adminMemberAgentCard = new AdminMemberAgentCard();
                      adminMemberAgentCard.setMemberId(Integer.parseInt(membershipId));
                      adminMemberAgentCard.setAgentId(adminPackageCard.getId());
                      adminMemberAgentCard.setCardCount(parsed);
                      if(!adminMemberAgentCardService.saveOrUpdate(adminMemberAgentCard)){
                          success.set(false);
                      }
                  });
              }
            }
        });
        return success.get();
    }*/
    @Transactional(rollbackFor = Exception.class)
    public boolean savePackages(AdminPackageCardData packageCardData) {
        if (packageCardData == null || packageCardData.getPackages() == null || packageCardData.getPackages().isEmpty()) {
            return false;
        }

        AtomicBoolean success = new AtomicBoolean(true);
        List<AdminPackageCard> adminPackageCardList = packageCardData.getPackages().stream().map(this::buildAdminPackageCardFromItem).collect(Collectors.toList());
        saveOrUpdateBatch(adminPackageCardList);
        List<AdminMemberAgentCard> adminMemberAgentCards = packageCardData.getPackages().stream().map(
                packageItem -> packageItem.getMembershipCards().entrySet().stream().map(entry -> {
                    Long memberId = Long.valueOf(entry.getKey());
                    int cardCount = Integer.parseInt(entry.getValue().toString());
                    AdminMemberAgentCard adminMemberAgentCard = new AdminMemberAgentCard();
                    adminMemberAgentCard.setMemberId(memberId);
                    if(StrUtil.isNotEmpty(packageItem.getId())){
                        adminMemberAgentCard.setAgentId(Long.valueOf(packageItem.getId()));
                    }else{
                        AdminPackageCard matchedCard = findMatchingPackageCard(adminPackageCardList, packageItem);
                        if (matchedCard != null && matchedCard.getId() != null) {
                            adminMemberAgentCard.setAgentId(matchedCard.getId());
                        }
                    }
                    adminMemberAgentCard.setCardCount(cardCount);
                    return adminMemberAgentCard;
                }).collect(Collectors.toList())).flatMap(List::stream).collect(Collectors.toList());
        List<Long> removeIds = adminPackageCardList.stream().
                map(AdminPackageCard::getId).filter(Objects::nonNull).collect(Collectors.toList());
        if (CollectionUtil.isNotEmpty(removeIds))
            adminMemberAgentCardService.remove(new LambdaQueryWrapper<AdminMemberAgentCard>().in(AdminMemberAgentCard::getAgentId, removeIds));
        adminMemberAgentCardService.saveBatch(adminMemberAgentCards);
        System.out.println("保存结果：" + success.get());
        return true;
    }

    private AdminPackageCard findMatchingPackageCard(List<AdminPackageCard> packageCards, PackageData packageItem) {
        // 根据业务需求实现匹配逻辑，例如根据套餐名称匹配
        return packageCards.stream()
                .filter(card -> card.getPackageName() != null &&
                        card.getPackageName().equals(packageItem.getName()))
                .findFirst()
                .orElse(null);
    }

    private AdminPackageCard buildAdminPackageCardFromItem(PackageData packageItem) {
        AdminPackageCard adminPackageCard = new AdminPackageCard();
        if(StrUtil.isNotEmpty(packageItem.getId())) {
            adminPackageCard.setId(Long.valueOf(packageItem.getId()));
        }
        adminPackageCard.setPackageName(packageItem.getName());
        adminPackageCard.setPackagePrice(packageItem.getPrice());
        adminPackageCard.setCardCount(packageItem.getCardCount());
        adminPackageCard.setDescription(packageItem.getDescription());
        adminPackageCard.setStatus(packageItem.getStatus());
        return adminPackageCard;
    }

    @Override
    public PageResult<AdminPackageCardVO> getPackageCardVOList(Integer page, Integer pageSize, Integer status) {
        log.info("查询套餐卡密关联列表（VO），页码：{}，每页数量：{}，状态：{}", page, pageSize, status);

        // 构建查询条件
        LambdaQueryWrapper<AdminPackageCard> queryWrapper = new LambdaQueryWrapper<>();
        if (status != null) {
            queryWrapper.eq(AdminPackageCard::getStatus, status);
        }
        queryWrapper.orderByDesc(AdminPackageCard::getUpdateTime);

        // 分页查询
        IPage<AdminPackageCard> pageResult = this.page(new Page<>(page, pageSize), queryWrapper);

        // 转换为VO对象
        List<AdminPackageCardVO> voList = new ArrayList<>();
        for (AdminPackageCard packageCard : pageResult.getRecords()) {
            AdminPackageCardVO vo = new AdminPackageCardVO();
            vo.setId(packageCard.getId());
            vo.setPackageName(packageCard.getPackageName());
            vo.setPackagePrice(AgentPriceUtil.activityPriceOrZero(packageCard));
            vo.setCardCount(packageCard.getCardCount());
            vo.setDescription(packageCard.getDescription());
            vo.setStatus(packageCard.getStatus());
            vo.setCreateTime(packageCard.getCreateTime());
            vo.setUpdateTime(packageCard.getUpdateTime());

            // 查询关联的会员代理卡信息
            List<AdminMemberAgentCard> agentCards = adminMemberAgentCardService.list(
                    new LambdaQueryWrapper<AdminMemberAgentCard>()
                            .eq(AdminMemberAgentCard::getAgentId, packageCard.getId())
            );

            List<Long> objects = new ArrayList<>();
            Map<String, Object> membershipCards = new HashMap<>();
            for (AdminMemberAgentCard agentCard : agentCards) {
                membershipCards.put(String.valueOf(agentCard.getMemberId()), agentCard.getCardCount());
                objects.add(agentCard.getMemberId());
            }
            vo.setMembershipCards(membershipCards);
            vo.setMembershipIds(objects);

            voList.add(vo);
        }

        return new PageResult<>(voList, pageResult.getTotal(), pageResult.getSize(), pageResult.getCurrent());
    }



    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updatePackageCard(AdminPackageCard packageCard) {
        log.info("更新套餐卡密关联，ID：{}", packageCard.getId());
        return this.updateById(packageCard);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deletePackageCard(Integer id) {
        log.info("删除套餐卡密关联，ID：{}", id);
        return this.removeById(id);
    }

}
