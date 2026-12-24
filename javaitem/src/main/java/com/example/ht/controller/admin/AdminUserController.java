package com.example.ht.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.dto.AdminUserDTO;
import com.example.ht.dto.AdminUserEditDTO;
import com.example.ht.dto.AdminUserQueryDTO;
import com.example.ht.dto.AdminUserUpdateDTO;
import com.example.ht.dto.AdminUserUpdateSuperiorDTO;
import com.example.ht.dto.ShopPopularityDTO;
import com.example.ht.dto.ShopPopularityPageDTO;
import com.example.ht.dto.ShopPopularityQueryDTO;
import com.example.ht.dto.ShopPopularityStatisticsDTO;
import com.example.ht.entity.BaseVisitCountAdjustLog;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.security.PermissionService;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.AdminUserService;
import com.example.ht.service.AdminShopPopularityService;
import com.example.ht.service.BaseVisitCountAdjustLogService;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shopstat.service.ShopStatService;
import com.example.ht.user.dto.SellerStatisticsDTO;
import com.example.ht.user.dto.UserStatisticsDTO;
import com.example.ht.user.entity.User;
import com.example.ht.user.service.UserService;
import com.example.ht.user.service.UserStatisticsService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 管理后台用户管理控制器
 * 提供用户列表查询、详情查询、状态更新、信息编辑、删除等功能
 *
 * @author ht
 * @since 2025-01-01
 */
@Slf4j
@RestController
@RequestMapping("/admin/user")
@RequiredArgsConstructor
@Tag(name = "Admin User Management", description = "管理后台用户管理接口")
public class AdminUserController {
    private static final String GLOBAL_DEFAULT_VISIT_COUNT_KEY = "global_default_visit_count";

    private final AdminUserService adminUserService;
    private final UserService userService;
    private final ShopInfoMapper shopInfoMapper;
    private final SystemConfigService systemConfigService;
    private final BaseVisitCountAdjustLogService adjustLogService;
    private final AdminShopPopularityService shopPopularityService;
    private final ShopStatService shopStatService;
    private final UserStatisticsService userStatisticsService;
    private final AdminPermissionUtil adminPermissionUtil;

    /**
     * 分页查询用户列表
     * 支持关键词搜索、状态筛选、性别筛选、地区筛选、店铺名搜索等
     */
    @GetMapping("/list")
    @Operation(summary = "分页查询用户列表", description = "支持多条件筛选和分页查询")
    public Result<PageResult<AdminUserDTO>> getUserList(AdminUserQueryDTO queryDTO) {
        adminPermissionUtil.checkAdminPermission("用户列表查询", PermissionService.PERM_USER_LIST);
        log.info("管理员请求查询用户列表: {}", queryDTO);

        try {
            PageResult<AdminUserDTO> result = adminUserService.getUserList(queryDTO);
            return Result.success(200, "查询成功", result);
        } catch (Exception e) {
            log.error("查询用户列表失败", e);
            return Result.error(500, "查询用户列表失败：" + e.getMessage());
        }
    }
    /**
     * 查询用户详情
     */
    @GetMapping("/{userId}")
    @Operation(summary = "查询用户详情", description = "根据用户ID查询用户详细信息")
    public Result<AdminUserDTO> getUserDetail(@PathVariable @Parameter(description = "用户ID") Long userId) {
        adminPermissionUtil.checkAdminPermission("用户详情查询", PermissionService.PERM_USER_LIST);
        log.info("管理员请求查询用户详情: userId={}", userId);

        try {
            AdminUserDTO userDetail = adminUserService.getUserDetail(userId);
            return Result.success(200, "查询成功", userDetail);
        } catch (Exception e) {
            log.error("查询用户详情失败: userId={}", userId, e);
            return Result.error(500, "查询用户详情失败：" + e.getMessage());
        }
    }




    /**
     * 更新用户状态（禁用/启用）
     */
    @PutMapping("/status")
    @Operation(summary = "更新用户状态", description = "禁用或启用用户账号")
    public Result<Boolean> updateUserStatus(@RequestBody @Valid AdminUserUpdateDTO updateDTO) {
        adminPermissionUtil.checkAdminPermission("用户状态管理", PermissionService.PERM_USER_LIST);
        log.info("管理员请求更新用户状态: {}", updateDTO);

        try {
            boolean success = adminUserService.updateUserStatus(updateDTO);
            String statusText = updateDTO.getStatus() == 1 ? "启用" : "禁用";
            return Result.success(200, statusText + "成功", success);
        } catch (Exception e) {
            log.error("更新用户状态失败: {}", updateDTO, e);
            return Result.error(500, "更新用户状态失败：" + e.getMessage());
        }
    }


    /**
     * 更新用户的上级
     */
    @PutMapping("/setsuperior")
    @Operation(summary = "更新用户状态", description = "禁用或启用用户账号")
    public Result<Boolean> updateUserSuperior(@RequestBody @Valid AdminUserUpdateSuperiorDTO updateDTO) {
        adminPermissionUtil.checkAdminPermission("用户上级关系调整", PermissionService.PERM_USER_LIST);
        log.info("管理员调整关系用户关系: {}", updateDTO);

        try {

            boolean success = adminUserService.setsuperiorUserInfo(updateDTO);
            return Result.success(200, "调整关系成功", success);
        } catch (Exception e) {
            log.error("更新用户状态失败: {}", updateDTO, e);
            return Result.error(500, "更新用户状态失败：" + e.getMessage());
        }
    }

    /**
     * 编辑用户信息
     */
    @PutMapping("/edit")
    @Operation(summary = "编辑用户信息", description = "修改用户基本信息")
    public Result<Boolean> editUserInfo(@RequestBody @Valid AdminUserEditDTO editDTO) {
        adminPermissionUtil.checkAdminPermission("用户信息编辑", PermissionService.PERM_USER_LIST);
        log.info("管理员请求编辑用户信息: {}", editDTO);

        try {
            boolean success = adminUserService.editUserInfo(editDTO);
            return Result.success(200, "编辑成功", success);
        } catch (Exception e) {
            log.error("编辑用户信息失败: {}", editDTO, e);
            return Result.error(500, "编辑用户信息失败：" + e.getMessage());
        }
    }

    /**
     * 删除用户
     * 逻辑删除，并清空openid/unionid/phone/email，避免微信再次注册冲突
     */
    @DeleteMapping("/delUser/{userId}")
    @Operation(summary = "删除用户", description = "逻辑删除用户，清空唯一标识以允许重新注册")
    public Result<Boolean> deleteUser(@PathVariable @Parameter(description = "用户ID") Long userId) {
        adminPermissionUtil.checkAdminPermission("用户删除管理", PermissionService.PERM_USER_LIST);
        log.info("管理员请求删除用户: userId={}", userId);

        try {
            boolean success = adminUserService.deleteUser(userId);
            return Result.success(200, "删除成功", success);
        } catch (Exception e) {
            log.error("删除用户失败: userId={}", userId, e);
            return Result.error(500, "删除用户失败：" + e.getMessage());
        }
    }

    /**
     * 获取用户统计信息
     */
    @GetMapping("/statistics")
    @Operation(summary = "获取用户统计信息", description = "总用户数、活跃用户数、今日新增等")
    public Result<Map<String, Object>> getUserStatistics() {
        adminPermissionUtil.checkAdminPermission("用户统计查询", PermissionService.PERM_USER_LIST);
        log.info("管理员请求查询用户统计信息");

        try {
            Map<String, Object> statistics = adminUserService.getUserStatistics();
            return Result.success(200, "查询成功", statistics);
        } catch (Exception e) {
            log.error("查询用户统计信息失败", e);
            return Result.error(500, "查询统计信息失败：" + e.getMessage());
        }
    }

    /**
     * 管理端 - 查询指定用户的通用统计数据
     * 粉丝、关注、动态、获赞、商品、访客
     */
    @GetMapping("/{userId}/statistics")
    @Operation(summary = "查询用户统计数据", description = "按用户ID查询该用户的粉丝、关注、动态、获赞、商品、访客等统计")
    public Result<UserStatisticsDTO> getUserStatisticsByUserId(@PathVariable Long userId) {
        adminPermissionUtil.checkAdminPermission("用户统计查询", PermissionService.PERM_USER_LIST);
        log.info("管理员查询用户统计数据: userId={}", userId);
        try {
            return Result.success(200, "查询成功", userStatisticsService.getUserStatistics(userId));
        } catch (Exception e) {
            log.error("查询用户统计数据失败: userId={}", userId, e);
            return Result.error(500, "查询用户统计数据失败：" + e.getMessage());
        }
    }

    /**
     * 管理端 - 查询指定用户的卖家统计数据
     * 销售额、成交订单、成交人数、客单价、提现、结算等，支持日期范围
     */
    @GetMapping("/{userId}/seller-statistics")
    @Operation(summary = "查询用户卖家统计", description = "按用户ID查询其作为卖家的销售统计数据，dateRange: today/yesterday/week/month")
    public Result<SellerStatisticsDTO> getSellerStatisticsByUserId(
            @PathVariable Long userId,
            @RequestParam(value = "dateRange", required = false, defaultValue = "today") String dateRange) {
        adminPermissionUtil.checkAdminPermission("用户统计查询", PermissionService.PERM_USER_LIST);
        log.info("管理员查询用户卖家统计: userId={}, dateRange={}", userId, dateRange);
        try {
            return Result.success(200, "查询成功", userStatisticsService.getSellerStatistics(userId, dateRange));
        } catch (Exception e) {
            log.error("查询用户卖家统计失败: userId={}, dateRange={}", userId, dateRange, e);
            return Result.error(500, "查询用户卖家统计失败：" + e.getMessage());
        }
    }

    /**
     * 获取用户注册趋势
     */
    @GetMapping("/registration-trend")
    @Operation(summary = "获取用户注册趋势", description = "查询最近N天的用户注册趋势")
    public Result<Map<String, Object>> getUserRegistrationTrend(
            @RequestParam(defaultValue = "7") @Parameter(description = "天数") int days) {
        adminPermissionUtil.checkAdminPermission("用户注册趋势查询", PermissionService.PERM_USER_LIST);
        log.info("管理员请求查询用户注册趋势: days={}", days);

        try {
            Map<String, Object> trend = adminUserService.getUserRegistrationTrend(days);
            return Result.success(200, "查询成功", trend);
        } catch (Exception e) {
            log.error("查询用户注册趋势失败: days={}", days, e);
            return Result.error(500, "查询注册趋势失败：" + e.getMessage());
        }
    }

    /**
     * 管理端 - 解绑用户微信
     */
    @PostMapping("/{userId}/unbindWechat")
    @Operation(summary = "解绑用户微信", description = "管理端解绑指定用户的微信绑定")
    public Result<Void> unbindWechat(@PathVariable Long userId) {
        adminPermissionUtil.checkAdminPermission("解绑用户微信", PermissionService.PERM_USER_LIST);
        User user = userService.getById(userId);
        if (user == null) {
            return Result.error("用户不存在");
        }
        if (user.getOpenid() == null || user.getOpenid().isEmpty()) {
            return Result.error("该用户未绑定微信");
        }

        User update = new User();
        update.setId(userId);
        update.setOpenid("");
        update.setUnionid(null);
        userService.updateById(update);

        log.info("管理员解绑用户 {} 的微信绑定", userId);
        return Result.success();
    }

    /**
     * 管理端 - 获取用户微信绑定信息
     */
    @GetMapping("/{userId}/wechatInfo")
    @Operation(summary = "获取用户微信绑定信息", description = "查询指定用户的微信绑定状态")
    public Result<Map<String, Object>> getUserWechatInfo(@PathVariable Long userId) {
        adminPermissionUtil.checkAdminPermission("用户微信绑定信息查询", PermissionService.PERM_USER_LIST);
        User user = userService.getById(userId);
        if (user == null) {
            return Result.error("用户不存在");
        }
        Map<String, Object> info = new HashMap<>();
        boolean bound = user.getOpenid() != null && !user.getOpenid().isEmpty();
        info.put("bound", bound);
        info.put("openid", bound ? user.getOpenid() : "");
        info.put("wxNumber", user.getWxNumber());
        return Result.success(info);
    }

    /**
     * 管理端 - 店铺人气列表及汇总。
     */
    @GetMapping("/shop-popularity/list")
    @Operation(summary = "店铺人气列表", description = "分页返回商家数量、基数、真实访问、总人气和筛选后的汇总")
    public Result<ShopPopularityPageDTO> getShopPopularityList(ShopPopularityQueryDTO queryDTO) {
        adminPermissionUtil.checkAdminPermission("店铺人气列表查询", PermissionService.PERM_USER_LIST);
        try {
            return Result.success(200, "查询成功", shopPopularityService.getPage(queryDTO));
        } catch (Exception e) {
            log.error("查询店铺人气列表失败: {}", queryDTO, e);
            return Result.error(500, "查询店铺人气列表失败：" + e.getMessage());
        }
    }

    /**
     * 管理端 - 店铺人气汇总。
     */
    @GetMapping("/shop-popularity/statistics")
    @Operation(summary = "店铺人气统计", description = "按当前筛选条件统计商家数、基数总和、真实访问总和和总人气")
    public Result<ShopPopularityStatisticsDTO> getShopPopularityStatistics(
            ShopPopularityQueryDTO queryDTO) {
        adminPermissionUtil.checkAdminPermission("店铺人气统计查询", PermissionService.PERM_USER_LIST);
        try {
            return Result.success(200, "查询成功", shopPopularityService.getStatistics(queryDTO));
        } catch (Exception e) {
            log.error("查询店铺人气统计失败: {}", queryDTO, e);
            return Result.error(500, "查询店铺人气统计失败：" + e.getMessage());
        }
    }

    /**
     * 管理端 - 获取店铺人气基数
     */
    @GetMapping("/{userId}/baseVisitCount")
    @Operation(summary = "获取店铺人气详情", description = "按店主用户ID查询配置基数、有效基数、真实访问和当前人气")
    public Result<ShopPopularityDTO> getUserBaseVisitCount(@PathVariable Long userId) {
        adminPermissionUtil.checkAdminPermission("店铺人气详情查询", PermissionService.PERM_USER_LIST);
        User user = userService.getById(userId);
        if (user == null) {
            return Result.error("用户不存在");
        }

        ShopPopularityDTO popularity = shopPopularityService.getByUserId(userId);
        if (popularity == null) {
            return Result.error("该用户暂无店铺");
        }
        return Result.success(popularity);
    }

    /**
     * 管理端 - 设置店铺人气基数
     */
    @PutMapping("/{userId}/baseVisitCount")
    @Operation(summary = "设置店铺人气基数", description = "按店主用户ID为店铺配置人气基数，会实时清理访问数缓存")
    @CacheEvict(cacheNames = "userVisitLog", key = "#userId")
    public Result<Void> setUserBaseVisitCount(
            @PathVariable Long userId,
            @RequestBody Map<String, Integer> requestBody) {
        adminPermissionUtil.checkAdminPermission("设置店铺人气基数", PermissionService.PERM_USER_LIST);
        User user = userService.getById(userId);
        if (user == null) {
            return Result.error("用户不存在");
        }

        if (requestBody == null || !requestBody.containsKey("baseVisitCount")) {
            return Result.error("人气基数参数缺失");
        }
        Integer baseVisitCount = requestBody.get("baseVisitCount");
        if (baseVisitCount != null && baseVisitCount < 0) {
            return Result.error("人气基数不能为负数");
        }

        ShopInfo shopInfo = shopInfoMapper.selectOne(new LambdaQueryWrapper<ShopInfo>()
                .eq(ShopInfo::getUserId, userId)
                .last("LIMIT 1"));
        if (shopInfo == null) {
            return Result.error("该用户暂无店铺");
        }

        int beforeEffectiveValue = resolveEffectiveBaseVisitCount(shopInfo);
        ShopInfo updateShopInfo = new ShopInfo();
        updateShopInfo.setId(shopInfo.getId());
        updateShopInfo.setBaseVisitCount(baseVisitCount);
        shopInfoMapper.updateById(updateShopInfo);

        // 记录调整日志
        int afterEffectiveValue = baseVisitCount == null
                ? resolveGlobalBaseVisitCount() : baseVisitCount;
        saveAdjustLog(user, shopInfo, beforeEffectiveValue,
                afterEffectiveValue - beforeEffectiveValue, afterEffectiveValue,
                baseVisitCount == null ? "恢复跟随全局" : "直接设置基数");
        shopStatService.updatePopularityBaseByUserId(userId, afterEffectiveValue);

        if (baseVisitCount == null) {
            log.info("管理员清空用户 {} 名下店铺 {} 的单独人气基数，恢复跟随全局", userId, shopInfo.getId());
        } else {
            log.info("管理员设置用户 {} 名下店铺 {} 的人气基数为 {}", userId, shopInfo.getId(), baseVisitCount);
        }
        return Result.success();
    }

    /**
     * 管理端 - 按增减值调整店铺人气基数
     */
    @PutMapping("/{userId}/baseVisitCount/adjust")
    @Operation(summary = "调整店铺人气基数", description = "按店主用户ID对店铺人气基数执行增减，支持正负数，结果不会小于0")
    @CacheEvict(cacheNames = "userVisitLog", key = "#userId")
    public Result<Integer> adjustUserBaseVisitCount(
            @PathVariable Long userId,
            @RequestBody Map<String, Integer> requestBody) {
        adminPermissionUtil.checkAdminPermission("调整店铺人气基数", PermissionService.PERM_USER_LIST);
        User user = userService.getById(userId);
        if (user == null) {
            return Result.error("用户不存在");
        }

        if (requestBody == null || !requestBody.containsKey("delta")) {
            return Result.error("增减值参数缺失");
        }

        Integer delta = requestBody.get("delta");
        if (delta == null) {
            return Result.error("增减值不能为空");
        }

        ShopInfo shopInfo = shopInfoMapper.selectOne(new LambdaQueryWrapper<ShopInfo>()
                .eq(ShopInfo::getUserId, userId)
                .last("LIMIT 1"));
        if (shopInfo == null) {
            return Result.error("该用户暂无店铺");
        }

        int currentBaseVisitCount = resolveEffectiveBaseVisitCount(shopInfo);
        long calculatedValue = (long) currentBaseVisitCount + delta;
        int nextBaseVisitCount = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, calculatedValue));

        ShopInfo updateShopInfo = new ShopInfo();
        updateShopInfo.setId(shopInfo.getId());
        updateShopInfo.setBaseVisitCount(nextBaseVisitCount);
        shopInfoMapper.updateById(updateShopInfo);

        // 记录调整日志
        saveAdjustLog(user, shopInfo, currentBaseVisitCount, delta, nextBaseVisitCount, null);
        shopStatService.updatePopularityBaseByUserId(userId, nextBaseVisitCount);

        log.info("管理员调整用户 {} 名下店铺 {} 的人气基数: 当前={}, 增减值={}, 调整后={}",
                userId, shopInfo.getId(), currentBaseVisitCount, delta, nextBaseVisitCount);
        return Result.success(nextBaseVisitCount);
    }

    /**
     * 管理端 - 人气调整历史记录
     */
    @GetMapping("/baseVisitCount/adjust/history")
    @Operation(summary = "人气调整历史记录", description = "分页查询所有店铺人气基数的调整历史")
    public Result<PageResult<BaseVisitCountAdjustLog>> getAdjustHistory(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String endTime) {
        adminPermissionUtil.checkAdminPermission("人气调整历史查询", PermissionService.PERM_USER_LIST);
        try {
            PageResult<BaseVisitCountAdjustLog> result =
                    adjustLogService.pageHistory(page, size, keyword, userId, startTime, endTime);
            return Result.success(200, "查询成功", result);
        } catch (Exception e) {
            log.error("查询人气调整历史失败", e);
            return Result.error(500, "查询调整历史失败：" + e.getMessage());
        }
    }

    private void saveAdjustLog(User user, ShopInfo shopInfo, Integer beforeValue,
                               Integer delta, Integer afterValue, String remark) {
        try {
            BaseVisitCountAdjustLog adjustLog = new BaseVisitCountAdjustLog();
            adjustLog.setUserId(user.getId());
            adjustLog.setUsername(user.getUsername());
            adjustLog.setShopName(shopInfo.getShopName());
            adjustLog.setBeforeValue(beforeValue);
            adjustLog.setDelta(delta);
            adjustLog.setAfterValue(afterValue);
            adjustLog.setRemark(remark);
            adjustLog.setCreateTime(LocalDateTime.now());

            // 操作人：当前登录管理员
            Long operatorId = SecurityUserUtil.currentUserIdOrNull();
            adjustLog.setOperatorId(operatorId);
            if (operatorId != null) {
                User operator = userService.getById(operatorId);
                if (operator != null) {
                    adjustLog.setOperatorName(
                            operator.getUsername() != null ? operator.getUsername()
                                    : String.valueOf(operatorId)
                    );
                } else {
                    adjustLog.setOperatorName(String.valueOf(operatorId));
                }
            } else {
                adjustLog.setOperatorName("系统");
            }

            adjustLogService.save(adjustLog);
        } catch (Exception e) {
            log.error("保存人气基数调整日志失败: userId={}", user.getId(), e);
        }
    }

    private int resolveEffectiveBaseVisitCount(ShopInfo shopInfo) {
        if (shopInfo.getBaseVisitCount() != null) {
            return Math.max(0, shopInfo.getBaseVisitCount());
        }

        return resolveGlobalBaseVisitCount();
    }

    private int resolveGlobalBaseVisitCount() {
        String globalValue = systemConfigService.getConfigValueByKey(GLOBAL_DEFAULT_VISIT_COUNT_KEY);
        if (globalValue == null || globalValue.trim().isEmpty()) {
            return 0;
        }

        try {
            return Math.max(0, Integer.parseInt(globalValue.trim()));
        } catch (NumberFormatException e) {
            log.warn("全局默认人气基数格式错误: {}", globalValue);
            return 0;
        }
    }
}
