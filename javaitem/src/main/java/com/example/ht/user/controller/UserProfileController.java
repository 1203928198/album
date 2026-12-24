package com.example.ht.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.Result;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.onboard.entity.MerchantOnboard;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.security.service.WxContentSecurityService;
import com.example.ht.user.cache.UserInfoCacheService;
import com.example.ht.user.dto.UserBriefDTO;
import com.example.ht.user.dto.UserProfileDTO;
import com.example.ht.user.dto.UserUpdateDTO;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.user.entity.User;
import com.example.ht.user.entity.UserOnlineStatus;
import com.example.ht.user.service.UserOnlineStatusService;
import com.example.ht.user.service.UserService;
import com.example.ht.user.util.UserAvatarResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;
import java.util.Map;

/**
 * 用户资料控制器
 */
@Slf4j
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
@Tag(name = "用户资料管理")
public class UserProfileController {
    private final UserService userService;
    private final UserOnlineStatusService userOnlineStatusService;
    private final UserInfoCacheService userInfoCacheService;
    private final UserAvatarResolver userAvatarResolver;
    private final com.example.ht.shop.service.ShopService shopService;
    private final com.example.ht.user.service.UserAlbumService userAlbumService;
    private final SysDocService sysDocService;
    private final WxContentSecurityService wxContentSecurityService;
    private final com.example.ht.onboard.mapper.MerchantOnboardMapper merchantOnboardMapper;
    private final com.example.ht.newdata.service.AdminPackageService adminPackageService;
    private final com.example.ht.newdata.mapper.AdminMemberAgentCardMapper adminMemberAgentCardMapper;
    private final com.example.ht.newdata.service.AdminPackageCardService adminPackageCardService;
    private final SystemConfigService systemConfigService;
    private final com.example.ht.util.BadgeUrlResolver badgeUrlResolver;
    /**
     * 丰富在线状态信息
     */
    private void enrichOnlineStatus(Long userId, UserProfileDTO profileDTO) {
        // 设置基本在线状态
        boolean isOnline = userOnlineStatusService.isUserOnline(userId);
        profileDTO.setIsOnline(isOnline ? 1 : 0);

        // 获取详细的在线状态信息
        List<UserOnlineStatus> sessions = userOnlineStatusService.getUserSessions(userId);
        if (!sessions.isEmpty()) {
            // 找到最新的活跃会话
            UserOnlineStatus latestSession = sessions.stream()
                    .max((s1, s2) -> s2.getLastActiveTime().compareTo(s1.getLastActiveTime()))
                    .orElse(sessions.get(0));

            profileDTO.setLastActiveTime(latestSession.getLastActiveTime());
            profileDTO.setOnlineStatus(latestSession.getOnlineStatus());
        } else {
            profileDTO.setLastActiveTime(null);
            profileDTO.setOnlineStatus(0); // 离线
        }
    }
    @GetMapping("/profile")
    @Operation(summary = "获取当前用户资料")
    public Result<UserProfileDTO> getProfile(@RequestParam(value = "lite", defaultValue = "false") Boolean lite) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        User user = userService.getById(userId);
        if (user == null) {
            return Result.error(404, "用户不存在");
        }

        UserProfileDTO profileDTO = Boolean.TRUE.equals(lite) ? convertToLiteDTO(user) : convertToDTO(user);

        // 添加在线状态信息
        enrichOnlineStatus(userId, profileDTO);
        return Result.success(profileDTO);
    }

    @PostMapping("/profile")
    @Operation(summary = "更新当前用户资料")
    public Result<Boolean> updateProfile(@Valid @RequestBody UserUpdateDTO updateDTO) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        User user = userService.getById(userId);
        if (user == null) {
            return Result.error(404, "用户不存在");
        }

        if (updateDTO.getQrCodeUrl() != null && !updateDTO.getQrCodeUrl().trim().isEmpty()) {
            return Result.error(400, "二维码请使用qrCodeDocId提交");
        }

        // 内容安全检测（微信小程序审核要求）
        if (updateDTO.getNickname() != null) {
            boolean nickOk = wxContentSecurityService.checkText(updateDTO.getNickname(), user.getOpenid(), 1);
            if (!nickOk) {
                return Result.error(400, "昵称包含违规内容，请修改后重试");
            }
        }
        if (updateDTO.getMemo() != null) {
            boolean memoOk = wxContentSecurityService.checkText(updateDTO.getMemo(), user.getOpenid(), 1);
            if (!memoOk) {
                return Result.error(400, "个人简介包含违规内容，请修改后重试");
            }
        }

        try {
            updateUserFromDTO(user, updateDTO);
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        }

        boolean success = userService.updateById(user);

        return success ? Result.success(true) : Result.error(500, "更新失败");
    }

    /**
     * 根据用户ID列表批量查询用户简要信息（走 Redis 缓存，仅返回展示字段，不含手机号等敏感信息）
     */
    @PostMapping("/batchGetByIds")
    @Operation(summary = "根据ID列表批量查询用户简要信息")
    public Result<List<UserBriefDTO>> batchGetByIds(@RequestBody List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Result.success(java.util.Collections.emptyList());
        }
        List<Long> idList = ids.stream()
                .filter(java.util.Objects::nonNull)
                .distinct()
                .limit(200)
                .collect(java.util.stream.Collectors.toList());
        if (idList.isEmpty()) {
            return Result.success(java.util.Collections.emptyList());
        }

        java.util.Map<Long, User> userMap = userInfoCacheService.batchGetUsers(idList);
        if (userMap.isEmpty()) {
            return Result.success(java.util.Collections.emptyList());
        }

        // 批量解析头像文档URL（docUrl > avatarUrl > avatarName）
        java.util.Map<Long, String> avatarDocUrls =
                userAvatarResolver.resolveDocUrls(userMap.values());

        List<UserBriefDTO> result = new java.util.ArrayList<>(idList.size());
        for (Long id : idList) {
            User user = userMap.get(id);
            if (user == null) {
                continue;
            }
            UserBriefDTO dto = new UserBriefDTO();
            dto.setUserId(user.getId());
            dto.setNickname(user.getNickname());
            dto.setAvatarUrl(userAvatarResolver.resolve(user, avatarDocUrls));
            dto.setAvatarName(user.getAvatarName());
            dto.setIsVip(user.getIsVip());
            dto.setIsAgent(user.getIsAgent());
            result.add(dto);
        }
        return Result.success(result);
    }

    /**
     * 根据用户ID获取用户资料
     */
    @GetMapping("/profile/{userId}")
    @Operation(summary = "根据用户ID获取用户资料", description = "根据指定的用户ID获取对应用户的详细资料信息")
    public Result<UserProfileDTO> getProfileById(@PathVariable Long userId) {
        // 参数验证
        if (userId == null || userId <= 0) {
            return Result.error(400, "用户ID参数错误");
        }

        // 查询用户信息
        User user = userService.getById(userId);
        if (user == null) {
            return Result.error(404, "用户不存在");
        }

        // 检查用户状态（可选：根据业务需求决定是否返回已禁用用户的信息）
        if (user.getStatus() != 1) {
            return Result.error(404, "用户不存在或已被禁用");
        }

        // 转换为DTO
        UserProfileDTO profileDTO = convertToDTO(user);

        // 添加在线状态信息
        enrichOnlineStatus(userId, profileDTO);

        // 可以根据业务需求决定是否返回敏感信息
        // 例如：对非当前用户隐藏邮箱、手机号等敏感信息
        Long currentUserId = SecurityUserUtil.currentUserIdOrNull();
        if (currentUserId == null || !currentUserId.equals(userId)) {
            // 对非本人隐藏敏感信息
            profileDTO.setEmail(null);
//            profileDTO.setPhone(null);
        }

        return Result.success(profileDTO);
    }
    /**
     * 转换User实体为DTO
     */
    private UserProfileDTO convertToDTO(User user) {
        UserProfileDTO dto = new UserProfileDTO();
        dto.setUserId(user.getId());
        dto.setUsername(user.getUsername());
        dto.setNickname(user.getNickname());
        dto.setEmail(user.getEmail());
        dto.setWxNumber(user.getWxNumber());
        if (user.getQrCodeDocId() != null) {
            dto.setQrCodeUrl(sysDocService.resolveAccessUrl(sysDocService.getById(user.getQrCodeDocId())));
        } else {
            dto.setQrCodeUrl(user.getQrCodeUrl());
        }
        dto.setQqNumber(user.getQqNumber());
        dto.setPhone(user.getPhone());
        dto.setOverseasContact(user.getOverseasContact());
        dto.setStatus(user.getStatus());
        dto.setCreateTime(user.getCreateTime());
        dto.setUpdateTime(user.getUpdateTime());
        dto.setAvatarName(user.getAvatarName());
        // 头像 URL：优先用 avatar_doc_id 解析，否则用历史 avatar_url
        if (user.getAvatarDocId() != null) {
            try {
                com.example.ht.doc.entity.SysDoc doc = sysDocService.getById(user.getAvatarDocId());
                if (doc != null) {
                    dto.setAvatarUrl(sysDocService.resolveAccessUrl(doc));
                } else {
                    dto.setAvatarUrl(user.getAvatarUrl());
                }
            } catch (Exception e) {
                log.warn("解析头像 doc 失败，userId: {}, docId: {}", user.getId(), user.getAvatarDocId(), e);
                dto.setAvatarUrl(user.getAvatarUrl());
            }
        } else {
            dto.setAvatarUrl(user.getAvatarUrl());
        }
        dto.setBackgroundImageName(user.getBackgroundImageName());
        dto.setGender(user.getGender());
        dto.setCountry(user.getCountry());
        dto.setProvince(user.getProvince());
        dto.setCity(user.getCity());
        dto.setIsVip(user.getIsVip());
        dto.setChatEnabled(user.getChatEnabled() != null && user.getChatEnabled());
        dto.setVipExpireTime(user.getVipExpireTime());
        // 解析VIP套餐图标URL（参考 MembershipController.getMembershipStatus）
        if (user.getPackageId() != null) {
            try {
                com.example.ht.newdata.entity.AdminPackage adminPackage = adminPackageService.getById(user.getPackageId());
                if (adminPackage != null && adminPackage.getIconDocId() != null) {
                    com.example.ht.doc.entity.SysDoc doc = sysDocService.getById(adminPackage.getIconDocId());
                    dto.setVipIconUrl(sysDocService.resolveAccessUrl(doc));
                }
            } catch (Exception e) {
                log.warn("解析VIP套餐图标失败: userId={}, packageId={}", user.getId(), user.getPackageId(), e);
            }
        }
        dto.setMemo(user.getMemo());

        // 获取店铺信息
        try {
            com.example.ht.shop.dto.ShopHomeDTO shopHomeDTO = shopService.homeMine(user.getId());
            if (shopHomeDTO != null) {
                dto.setShopLogo(shopHomeDTO.getShopLogo());
                dto.setShopQrCode(shopHomeDTO.getShopQrCode());
                dto.setShopLink(shopHomeDTO.getShopLink());
            }
        } catch (Exception e) {
            // 如果店铺不存在或查询失败，不影响用户资料返回
            dto.setShopLogo(null);
            dto.setShopQrCode(null);
            dto.setShopLink(null);
        }

        // 获取相册照片（最多9张）
        try {
            List<com.example.ht.user.entity.UserAlbum> albumList =
                userAlbumService.getUserAlbumPhotos(user.getId(), 9);
            List<String> photoUrls = albumList.stream()
                    .map(com.example.ht.user.entity.UserAlbum::getPhotoUrl)
                    .collect(java.util.stream.Collectors.toList());
            dto.setAlbumPhotos(photoUrls);
        } catch (Exception e) {
            // 如果查询失败，不影响用户资料返回
            log.warn("获取用户相册失败，userId: {}", user.getId(), e);
            dto.setAlbumPhotos(java.util.Collections.emptyList());
        }

        // 获取支付开通状态
        try {
            boolean hasPay = checkHasAnyMerchantSuccess(user.getId());
            dto.setHasWechatPay(hasPay);
        } catch (Exception e) {
            log.warn("获取商户支付状态失败，userId: {}", user.getId(), e);
            dto.setHasWechatPay(false);
        }

        // 支付图标（管理端动态配置，优先取上传图片URL）
        try {
            String payIconUrl = systemConfigService.getConfigValueByKey("pay_icon_url");
            dto.setPayIconUrl(resolveConfigUrl(payIconUrl));
        } catch (Exception e) {
            log.warn("读取支付图标配置失败, userId: {}", user.getId(), e);
            dto.setPayIconUrl(null);
        }

        dto.setMineBannerUrl(buildMineBannerUrl());

        // 代理商状态和图标
        dto.setIsAgent(user.getIsAgent());
        if (user.getIsAgent() != null && user.getIsAgent() == 1) {
            try {
                List<com.example.ht.newdata.entity.AdminMemberAgentCard> agentCards =
                    adminMemberAgentCardMapper.findByMemberId(user.getId().intValue());
                if (agentCards != null && !agentCards.isEmpty()) {
                    // 取第一个套餐的图标
                    Long agentId = agentCards.get(0).getAgentId();
                    com.example.ht.newdata.entity.AdminPackageCard packageCard =
                        adminPackageCardService.getById(agentId);
                    if (packageCard != null && packageCard.getPackageImage() != null) {
                        dto.setAgentIconUrl(badgeUrlResolver.resolve(packageCard.getPackageImage()));
                    }
                }
            } catch (Exception e) {
                log.warn("解析代理商套餐图标失败: userId={}", user.getId(), e);
            }
        }

        return dto;
    }

    private UserProfileDTO convertToLiteDTO(User user) {
        UserProfileDTO dto = new UserProfileDTO();
        dto.setUserId(user.getId());
        dto.setUsername(user.getUsername());
        dto.setNickname(user.getNickname());
        dto.setAvatarName(user.getAvatarName());
        dto.setMemo(user.getMemo());
        dto.setStatus(user.getStatus());
        dto.setCreateTime(user.getCreateTime());
        dto.setUpdateTime(user.getUpdateTime());
        dto.setIsVip(user.getIsVip());
        dto.setVipExpireTime(user.getVipExpireTime());
        dto.setGender(user.getGender());
        dto.setCountry(user.getCountry());
        dto.setProvince(user.getProvince());
        dto.setCity(user.getCity());
        dto.setChatEnabled(user.getChatEnabled() != null && user.getChatEnabled());
        dto.setIsAgent(user.getIsAgent());
        dto.setMineBannerUrl(buildMineBannerUrl());
        return dto;
    }

    private String buildMineBannerUrl() {
        String baseDomain = systemConfigService.getBaseDomain();
        String bannerPath = "/api/files/images/public/mine-banner.png";
        return baseDomain == null || baseDomain.isEmpty() ? bannerPath : baseDomain + bannerPath;
    }

    /**
     * 将配置值解析为完整可访问 URL：
     * 已带 http(s) 前缀的原样返回；相对路径补 baseDomain，避免小程序端无法加载相对地址。
     */
    private String resolveConfigUrl(String value) {
        return badgeUrlResolver.resolve(value);
    }

    /**
     * 检查用户是否有任何商户渠道已开通成功
     * 判断条件：进件状态为APPROVED + 协议已签署 + 任一渠道状态为Y
     */
    private boolean checkHasAnyMerchantSuccess(Long userId) {
        Long count = merchantOnboardMapper.selectCount(
                new LambdaQueryWrapper<MerchantOnboard>()
                        .eq(MerchantOnboard::getUserId, userId)
                        .eq(MerchantOnboard::getStatus, "APPROVED")
                        .eq(MerchantOnboard::getAgreementStatus, "Y")
                        .and(w -> w
                                .eq(MerchantOnboard::getWxStatus, "Y")
                                .or().eq(MerchantOnboard::getAliStatus, "Y")
                                .or().eq(MerchantOnboard::getUnionStatus, "Y")
                                .or().eq(MerchantOnboard::getBankStatus, "Y")
                        )
        );
        return count != null && count > 0;
    }

    /**
     * 从DTO更新User实体
     */
    private void updateUserFromDTO(User user, UserUpdateDTO updateDTO) {
        if (updateDTO.getNickname() != null) user.setNickname(updateDTO.getNickname());
        if (updateDTO.getEmail() != null) user.setEmail(updateDTO.getEmail());
        if (updateDTO.getWxNumber() != null) user.setWxNumber(updateDTO.getWxNumber());
        if (updateDTO.getQrCodeDocId() != null) {
            validateDocOwnership(user.getId(), updateDTO.getQrCodeDocId());
            user.setQrCodeDocId(updateDTO.getQrCodeDocId());
        }
        if (updateDTO.getQqNumber() != null) user.setQqNumber(updateDTO.getQqNumber());
        if (updateDTO.getPhone() != null) user.setPhone(updateDTO.getPhone());
        if (updateDTO.getOverseasContact() != null) user.setOverseasContact(updateDTO.getOverseasContact());
        if (updateDTO.getAvatarName() != null) user.setAvatarName(updateDTO.getAvatarName());
        if (updateDTO.getAvatarDocId() != null) {
            validateDocOwnership(user.getId(), updateDTO.getAvatarDocId());
            user.setAvatarDocId(updateDTO.getAvatarDocId());
        }
        if (updateDTO.getBackgroundImageName() != null) user.setBackgroundImageName(updateDTO.getBackgroundImageName());
        if (updateDTO.getGender() != null) user.setGender(updateDTO.getGender());
        if (updateDTO.getCountry() != null) user.setCountry(updateDTO.getCountry());
        if (updateDTO.getProvince() != null) user.setProvince(updateDTO.getProvince());
        if (updateDTO.getCity() != null) user.setCity(updateDTO.getCity());
        if (updateDTO.getMemo() != null) user.setMemo(updateDTO.getMemo());
//        if (updateDTO.getViewMode() != null) user.setViewMode(updateDTO.getViewMode());
    }

    /**
     * 保存聊天设置
     */
    @PostMapping("/settings/chat")
    @Operation(summary = "保存聊天开关设置")
    public Result<Boolean> saveChatSettings(@RequestBody Map<String, Boolean> body) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        Boolean enabled = body.get("enabled");
        User user = userService.getById(userId);
        if (user == null) {
            return Result.error(404, "用户不存在");
        }
        user.setChatEnabled(enabled != null && enabled);
        userService.updateById(user);
        return Result.success(true);
    }

    /**
     * 获取聊天设置
     */
    @GetMapping("/settings/chat")
    @Operation(summary = "获取聊天开关设置")
    public Result<Map<String, Boolean>> getChatSettings() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }
        User user = userService.getById(userId);
        if (user == null) {
            return Result.error(404, "用户不存在");
        }
        Map<String, Boolean> result = new java.util.HashMap<>();
        result.put("enabled", user.getChatEnabled() != null && user.getChatEnabled());
        return Result.success(result);
    }

    private void validateDocOwnership(Long userId, Long docId) {
        if (docId == null) {
            return;
        }
        com.example.ht.doc.entity.SysDoc doc = sysDocService.getById(docId);
        if (doc == null) {
            throw new IllegalArgumentException("资源不存在: " + docId);
        }
        if (userId != null && doc.getOwnerUserId() != null && !userId.equals(doc.getOwnerUserId())) {
            throw new IllegalArgumentException("无权使用该资源: " + docId);
        }
    }
}
