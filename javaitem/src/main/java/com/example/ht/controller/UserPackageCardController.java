package com.example.ht.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.Result;
import com.example.ht.membership.dto.AgentCardConfigVO;
import com.example.ht.membership.entity.AgentPackageCardConfig;
import com.example.ht.membership.mapper.AgentPackageCardConfigMapper;
import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.entity.AdminPackageCard;
import com.example.ht.newdata.mapper.AdminPackageMapper;
import com.example.ht.newdata.service.AdminPackageCardService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping({"/packageCard", "/api/packageCard"})
@Tag(name = "PackageCard", description = "代理商管理")
@RequiredArgsConstructor
@Validated
@Slf4j
public class UserPackageCardController {

    private final AdminPackageCardService packageCardService;
    private final AgentPackageCardConfigMapper agentPackageCardConfigMapper;
    private final AdminPackageMapper adminPackageMapper;

    @PostMapping("/all")
    public Result<List<Map<String, Object>>> getPackageCardList() {
        List<AdminPackageCard> list = packageCardService.list(new LambdaQueryWrapper<AdminPackageCard>()
                .eq(AdminPackageCard::getStatus, 1)
                .orderByAsc(AdminPackageCard::getSortOrder)
                .orderByAsc(AdminPackageCard::getId));

        List<Map<String, Object>> result = new ArrayList<>();
        // 收集所有会员套餐ID和代理商套餐ID，批量查询名称
        Set<Long> allMembershipIds = new HashSet<>();
        Set<Long> allAgentPackageIds = new HashSet<>();
        Map<Long, List<AgentPackageCardConfig>> configMap = new HashMap<>();

        for (AdminPackageCard card : list) {
            List<AgentPackageCardConfig> configs = agentPackageCardConfigMapper.selectByAgentPackageId(card.getId());
            configMap.put(card.getId(), configs);
            for (AgentPackageCardConfig config : configs) {
                int cardType = config.getCardType() != null ? config.getCardType() : 1;
                if (cardType == 1 && config.getMembershipPackageId() != null) {
                    allMembershipIds.add(config.getMembershipPackageId());
                } else if (cardType == 2 && config.getTargetAgentPackageId() != null) {
                    allAgentPackageIds.add(config.getTargetAgentPackageId());
                }
            }
        }

        // 查询所有未删除的会员套餐，建立名称映射
        List<AdminPackage> allPackages = adminPackageMapper.findByStatus(1);
        Map<Long, String> packageNameMap = new HashMap<>();
        for (AdminPackage pkg : allPackages) {
            packageNameMap.put(pkg.getId().longValue(), pkg.getPackageName());
        }

        // 查询代理商套餐名称映射
        Map<Long, String> agentPackageNameMap = new HashMap<>();
        if (!allAgentPackageIds.isEmpty()) {
            for (AdminPackageCard agentPkg : packageCardService.listByIds(allAgentPackageIds)) {
                agentPackageNameMap.put(agentPkg.getId(), agentPkg.getPackageName());
            }
        }

        for (AdminPackageCard card : list) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", card.getId());
            item.put("packageName", card.getPackageName());
            item.put("packagePrice", card.getPackagePrice());
            item.put("discountRate", card.getDiscountRate());
            item.put("description", card.getDescription());
            item.put("sortOrder", card.getSortOrder());
            item.put("status", card.getStatus());
            item.put("agentLevel", card.getAgentLevel());
            item.put("activityPrice", card.getActivityPrice());
            item.put("activityStartTime", card.getActivityStartTime());
            item.put("activityEndTime", card.getActivityEndTime());
            item.put("durationType", card.getDurationType());
            item.put("durationValue", card.getDurationValue());
            item.put("packageImage", card.getPackageImage());

            // 附带赠送卡密配置详情
            List<AgentPackageCardConfig> configs = configMap.get(card.getId());
            List<AgentCardConfigVO> cardConfigs = new ArrayList<>();
            int totalCardCount = 0;
            if (configs != null) {
                for (AgentPackageCardConfig config : configs) {
                    int cardType = config.getCardType() != null ? config.getCardType() : 1;
                    AgentCardConfigVO vo = new AgentCardConfigVO();
                    vo.setId(config.getId());
                    vo.setCardCount(config.getCardCount());
                    vo.setCardType(cardType);

                    if (cardType == 2) {
                        vo.setTargetAgentPackageId(config.getTargetAgentPackageId());
                        String agentName = agentPackageNameMap.get(config.getTargetAgentPackageId());
                        if (agentName == null) continue;
                        vo.setTargetAgentPackageName(agentName);
                    } else {
                        vo.setMembershipPackageId(config.getMembershipPackageId());
                        String name = packageNameMap.get(config.getMembershipPackageId());
                        if (name == null) continue;
                        vo.setMembershipPackageName(name);
                    }

                    cardConfigs.add(vo);
                    totalCardCount += config.getCardCount();
                }
            }
            item.put("cardConfigs", cardConfigs);
            item.put("cardCount", totalCardCount);

            result.add(item);
        }

        return Result.success(result);
    }

}
