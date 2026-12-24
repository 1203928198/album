package com.example.ht.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.common.ErrorCode;
import com.example.ht.common.PageResult;
import com.example.ht.dto.*;
import com.example.ht.entity.WalletAccount;
import com.example.ht.mapper.WalletAccountMapper;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.user.cache.UserInfoCacheService;
import com.example.ht.user.entity.User;
import com.example.ht.exception.BusinessException;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.service.AdminUserService;
import com.example.ht.service.AdminShopPopularityService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.example.ht.service.AdminUserService;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import com.example.ht.commission.entity.UserReferral;
import com.example.ht.commission.mapper.UserReferralMapper;

/**
 * 管理后台用户管理Service实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Service
@Slf4j
public class AdminUserServiceImpl extends ServiceImpl<UserMapper, User> implements AdminUserService {


    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Autowired
    private ShopInfoMapper shopInfoMapper;

    @Autowired
    private AdminShopPopularityService shopPopularityService;

    @Autowired
    private WalletAccountMapper walletAccountMapper;

    @Autowired
    private UserReferralMapper userReferralMapper;

    private  AdminUserService adminUserService;

    @Autowired
    private SysDocService sysDocService;

    @Autowired
    private UserInfoCacheService userInfoCacheService;

    /**
     * 更新用户后同步清理 Redis 用户信息缓存，保证产品列表展示的用户数据实时一致。
     * 覆盖管理后台编辑用户/改状态/改推荐人/清空用户标识等所有 updateById 入口。
     */
    @Override
    public boolean updateById(User entity) {
        boolean updated = super.updateById(entity);
        if (updated && entity != null && entity.getId() != null) {
            userInfoCacheService.evict(entity.getId());
        }
        return updated;
    }

    @Override
    public PageResult<AdminUserDTO> getUserList(AdminUserQueryDTO queryDTO) {
        log.info("管理后台查询用户列表: {}", queryDTO);

        // 构建查询条件
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();

        // 关键词搜索
        if (StringUtils.hasText(queryDTO.getKeyword())) {
            wrapper.and(w -> w.like(User::getUsername, queryDTO.getKeyword())
                    .or().like(User::getNickname, queryDTO.getKeyword())
                    .or().like(User::getEmail, queryDTO.getKeyword())
                    .or().like(User::getPhone, queryDTO.getKeyword()));
        }

        // 店铺名搜索（需要关联查询）
        if (StringUtils.hasText(queryDTO.getShopName())) {
            // 先查询符合店铺名的userId列表（只投影user_id，避免拉取整行店铺实体）
            List<Long> userIds = shopInfoMapper.selectList(
                    new LambdaQueryWrapper<ShopInfo>()
                            .select(ShopInfo::getUserId)
                            .like(ShopInfo::getShopName, queryDTO.getShopName())
            ).stream().map(ShopInfo::getUserId).filter(Objects::nonNull).distinct().collect(Collectors.toList());

            if (!userIds.isEmpty()) {
                wrapper.in(User::getId, userIds);
            } else {
                // 没有符合条件的店铺，返回空结果
                return new PageResult<>(new ArrayList<>(), 0L, queryDTO.getPage(), queryDTO.getSize());
            }
        }

        // 昵称单独筛选
        if (StringUtils.hasText(queryDTO.getNickname())) {
            wrapper.like(User::getNickname, queryDTO.getNickname());
        }

        // 状态筛选
        if (queryDTO.getStatus() != null) {
            wrapper.eq(User::getStatus, queryDTO.getStatus());
        }

        // 配置状态筛选：custom-单店配置，global-跟随全局（含暂无店铺）
        if ("custom".equals(queryDTO.getBaseSource()) || "global".equals(queryDTO.getBaseSource())) {
            // 单店配置的用户ID列表，跟随全局即其补集（只投影user_id，避免拉取整行店铺实体）
            List<Long> customBaseUserIds = shopInfoMapper.selectList(
                    new LambdaQueryWrapper<ShopInfo>()
                            .select(ShopInfo::getUserId)
                            .isNotNull(ShopInfo::getBaseVisitCount)
            ).stream().map(ShopInfo::getUserId).filter(Objects::nonNull).distinct().collect(Collectors.toList());

            if ("custom".equals(queryDTO.getBaseSource())) {
                if (customBaseUserIds.isEmpty()) {
                    return new PageResult<>(new ArrayList<>(), 0L, queryDTO.getPage(), queryDTO.getSize());
                }
                wrapper.in(User::getId, customBaseUserIds);
            } else if (!customBaseUserIds.isEmpty()) {
                wrapper.notIn(User::getId, customBaseUserIds);
            }
        }

        // 性别筛选
        if (queryDTO.getGender() != null) {
            wrapper.eq(User::getGender, queryDTO.getGender());
        }

        // 地区筛选
        if (StringUtils.hasText(queryDTO.getProvince())) {
            wrapper.eq(User::getProvince, queryDTO.getProvince());
        }
        if (StringUtils.hasText(queryDTO.getCity())) {
            wrapper.eq(User::getCity, queryDTO.getCity());
        }

        // 时间范围
        if (StringUtils.hasText(queryDTO.getStartTime())) {
            wrapper.ge(User::getCreateTime, LocalDateTime.parse(queryDTO.getStartTime() + " 00:00:00", FORMATTER));
        }
        if (StringUtils.hasText(queryDTO.getEndTime())) {
            wrapper.le(User::getCreateTime, LocalDateTime.parse(queryDTO.getEndTime() + " 23:59:59", FORMATTER));
        }

        // 排序
        if ("create_time".equals(queryDTO.getSortField())) {
            if ("asc".equals(queryDTO.getSortDirection())) {
                wrapper.orderByAsc(User::getCreateTime);
            } else {
                wrapper.orderByDesc(User::getCreateTime);
            }
        } else if ("update_time".equals(queryDTO.getSortField())) {
            if ("asc".equals(queryDTO.getSortDirection())) {
                wrapper.orderByAsc(User::getUpdateTime);
            } else {
                wrapper.orderByDesc(User::getUpdateTime);
            }
        } else {
            wrapper.orderByDesc(User::getCreateTime);
        }

        // 分页查询
        Page<User> page = new Page<>(queryDTO.getPage(), queryDTO.getSize());
        IPage<User> result = this.page(page, wrapper);

        List<Long> pageUserIds = result.getRecords().stream()
                .map(User::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        Map<Long, ShopPopularityDTO> popularityMap =
                shopPopularityService.getByUserIds(pageUserIds);

        // 批量查询本页用户钱包账户（原先循环内逐行查询，N+1）
        Map<Long, List<WalletAccount>> walletMap = pageUserIds.isEmpty()
                ? Collections.emptyMap()
                : walletAccountMapper.selectList(
                        new LambdaQueryWrapper<WalletAccount>().in(WalletAccount::getUserId, pageUserIds)
                ).stream()
                        .filter(account -> account.getUserId() != null)
                        .collect(Collectors.groupingBy(WalletAccount::getUserId));

        // 批量解析本页用户头像访问地址（原先循环内逐行查询文档表，N+1）
        List<Long> avatarDocIds = result.getRecords().stream()
                .map(User::getAvatarDocId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, String> avatarUrlMap = avatarDocIds.isEmpty()
                ? Collections.emptyMap()
                : sysDocService.resolveAccessUrlByIds(avatarDocIds);

        // 批量查询本页用户的上级用户（原先循环内逐行 getById，N+1）
        Set<Long> superiorIds = result.getRecords().stream()
                .map(User::getSuperiorUserId)
                .filter(Objects::nonNull)
                .filter(superiorId -> superiorId != 0)
                .map(Integer::longValue)
                .collect(Collectors.toSet());
        Map<Long, User> superiorMap = superiorIds.isEmpty()
                ? Collections.emptyMap()
                : this.listByIds(superiorIds).stream()
                        .filter(superior -> superior.getId() != null)
                        .collect(Collectors.toMap(User::getId, superior -> superior, (a, b) -> a));

        // 转换为DTO（包含店铺信息和钱包信息）
        List<AdminUserDTO> dtoList = new ArrayList<>();
        for (User user : result.getRecords()) {
            AdminUserDTO dto = convertToDTO(user, avatarUrlMap);

            // 批量查询店铺与人气，避免列表逐行统计访问次数。
            applyPopularity(dto, popularityMap.get(user.getId()));

            // 钱包余额（取批量查询结果）
            for (WalletAccount account : walletMap.getOrDefault(user.getId(), Collections.emptyList())) {
                if (account.getAccountType() == 1) {
                    // 自营账户
                    dto.setSelfBalance(account.getBalanceCent());
                } else if (account.getAccountType() == 2) {
                    // 佣金账户
                    dto.setCommissionBalance(account.getBalanceCent());
                }
            }

            // TODO: 查询卡密数量（需要卡密表）
            dto.setKeyNum(0);

            //上级用户的信息（取批量查询结果）
            dto.setSuperiorUserName("");
            Integer superiorUserId = user.getSuperiorUserId();
            if (superiorUserId != null && superiorUserId != 0) {
                User userdis = superiorMap.get(superiorUserId.longValue());
                if (userdis != null) {
                    dto.setSuperiorUserName(userdis.getUsername()); // getUsername() 可能为 null，但 set 通常允许
                }
            }


            dtoList.add(dto);
        }

        return new PageResult<>(dtoList, result.getTotal(), queryDTO.getPage(), queryDTO.getSize());
    }

    @Override
    public AdminUserDTO getUserDetail(Long userId) {
        log.info("管理后台查询用户详情: userId={}", userId);

        User user = this.getById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND.code(), ErrorCode.USER_NOT_FOUND.msg());
        }

        AdminUserDTO dto = convertToDTO(user);
        applyPopularity(dto, shopPopularityService.getByUserId(userId));
        
        // TODO: 查询用户的商品数量和订单数量
        dto.setProductCount(0L);
        dto.setOrderCount(0L);
        
        // TODO: 查询用户认证状态
        dto.setAuthStatus(0);
        dto.setAuthStatusText("未认证");

        return dto;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateUserStatus(AdminUserUpdateDTO updateDTO) {
        log.info("管理后台更新用户状态: {}", updateDTO);

        User user = this.getById(updateDTO.getUserId());
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND.code(), ErrorCode.USER_NOT_FOUND.msg());
        }

        // 不能禁用管理员账户
        if ("admin".equals(user.getUsername()) && updateDTO.getStatus() == 0) {
            throw new BusinessException(ErrorCode.CANNOT_DISABLE_ADMIN.code(), ErrorCode.CANNOT_DISABLE_ADMIN.msg());
        }

        user.setStatus(updateDTO.getStatus());
        user.setUpdateTime(LocalDateTime.now());
        
        boolean success = this.updateById(user);
        if (success) {
            log.info("用户状态更新成功: userId={}, status={}, reason={}", 
                    updateDTO.getUserId(), updateDTO.getStatus(), updateDTO.getReason());
        }
        
        return success;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setsuperiorUserInfo(AdminUserUpdateSuperiorDTO updateDTO) {
        log.info("管理后台调整关系: userId={}, newSuperiorId={}",
                updateDTO.getUserId(), updateDTO.getId());

        Long userId = updateDTO.getUserId();
        Long newReferrerId = updateDTO.getId();

        // 1. 校验用户存在
        User user = this.getById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND.code(), ErrorCode.USER_NOT_FOUND.msg());
        }

        // 2. 校验不能自己推荐自己
        if (newReferrerId != null && newReferrerId.equals(userId)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "不能将自己设为推荐人");
        }

        // 3. 校验新推荐人存在（如果不为空）
        if (newReferrerId != null && newReferrerId != 0) {
            User newReferrer = this.getById(newReferrerId);
            if (newReferrer == null) {
                throw new BusinessException(ErrorCode.USER_NOT_FOUND.code(), "推荐人不存在");
            }

            // 4. 校验不能形成循环推荐
            if (checkCircularReferral(userId, newReferrerId)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "不能形成循环推荐关系");
            }
        }

        // 5. 更新 sys_user 表
        user.setSuperiorUserId(newReferrerId != null ? newReferrerId.intValue() : null);
        user.setUpdateTime(LocalDateTime.now());
        this.updateById(user);

        // 6. 同步更新 user_referral 表
        UserReferral userReferral = userReferralMapper.selectOne(
            new LambdaQueryWrapper<UserReferral>()
                .eq(UserReferral::getUserId, userId)
                .eq(UserReferral::getStatus, UserReferral.STATUS_VALID)
        );

        if (userReferral != null) {
            // 已有推荐关系，更新
            userReferral.setReferrerId(newReferrerId);
            userReferral.setUpdateTime(LocalDateTime.now());

            // 更新推荐路径
            if (newReferrerId != null && newReferrerId != 0) {
                String newPath = buildReferralPath(newReferrerId, userId);
                userReferral.setReferralPath(newPath);
            } else {
                userReferral.setReferralPath(String.valueOf(userId));
            }

            userReferralMapper.updateById(userReferral);
        } else if (newReferrerId != null && newReferrerId != 0) {
            // 没有推荐关系且新推荐人不为空，创建新记录
            userReferral = new UserReferral();
            userReferral.setUserId(userId);
            userReferral.setReferrerId(newReferrerId);
            userReferral.setReferralCode("REF" + String.format("%06d", userId));
            userReferral.setReferralPath(buildReferralPath(newReferrerId, userId));
            userReferral.setLevel(1);
            userReferral.setStatus(UserReferral.STATUS_VALID);
            userReferral.setBindTime(LocalDateTime.now());
            userReferral.setBindSource(UserReferral.BIND_SOURCE_OTHER); // 4=其他来源（管理员调整）
            userReferral.setCreateTime(LocalDateTime.now());
            userReferral.setUpdateTime(LocalDateTime.now());

            userReferralMapper.insert(userReferral);
        }

        log.info("调整推荐关系成功: userId={}, newReferrerId={}", userId, newReferrerId);
        return true;
    }

    /**
     * 检查是否会形成循环推荐
     * @param userId 当前用户ID
     * @param newReferrerId 新推荐人ID
     * @return true=会形成循环，false=不会
     */
    private boolean checkCircularReferral(Long userId, Long newReferrerId) {
        if (newReferrerId == null || newReferrerId == 0) {
            return false;
        }

        // 检查1: 新推荐人的上级链是否包含当前用户
        UserReferral newReferrerReferral = userReferralMapper.selectOne(
            new LambdaQueryWrapper<UserReferral>()
                .eq(UserReferral::getUserId, newReferrerId)
                .eq(UserReferral::getStatus, UserReferral.STATUS_VALID)
        );

        if (newReferrerReferral != null && newReferrerReferral.getReferralPath() != null) {
            String[] pathIds = newReferrerReferral.getReferralPath().split(",");
            for (String pathId : pathIds) {
                if (String.valueOf(userId).equals(pathId.trim())) {
                    log.warn("检测到循环推荐(上级链): userId={}, newReferrerId={}, path={}",
                            userId, newReferrerId, newReferrerReferral.getReferralPath());
                    return true;
                }
            }
        }

        // 检查2: 当前用户的下级链是否包含新推荐人（递归检查）
        if (hasSubordinate(userId, newReferrerId, new HashSet<>())) {
            log.warn("检测到循环推荐(下级链): userId={}, newReferrerId={}", userId, newReferrerId);
            return true;
        }

        return false;
    }

    /**
     * 递归检查某用户的下级中是否包含目标用户
     * @param userId 当前用户ID
     * @param targetId 目标用户ID
     * @param visited 已访问的用户ID集合（防止无限递归）
     */
    private boolean hasSubordinate(Long userId, Long targetId, Set<Long> visited) {
        if (visited.contains(userId)) {
            return false; // 防止无限递归
        }
        visited.add(userId);

        // 限制递归深度，防止性能问题
        if (visited.size() > 100) {
            log.warn("循环检查递归深度超过100层，userId={}", userId);
            return false;
        }

        List<UserReferral> subordinates = userReferralMapper.selectList(
            new LambdaQueryWrapper<UserReferral>()
                .eq(UserReferral::getReferrerId, userId)
                .eq(UserReferral::getStatus, UserReferral.STATUS_VALID)
        );

        for (UserReferral sub : subordinates) {
            if (sub.getUserId().equals(targetId)) {
                return true;
            }
            if (hasSubordinate(sub.getUserId(), targetId, visited)) {
                return true;
            }
        }

        return false;
    }

    /**
     * 构建推荐路径
     * @param referrerId 推荐人ID
     * @param userId 用户ID
     */
    private String buildReferralPath(Long referrerId, Long userId) {
        UserReferral referrerReferral = userReferralMapper.selectOne(
            new LambdaQueryWrapper<UserReferral>()
                .eq(UserReferral::getUserId, referrerId)
                .eq(UserReferral::getStatus, UserReferral.STATUS_VALID)
        );

        if (referrerReferral != null && referrerReferral.getReferralPath() != null) {
            return referrerReferral.getReferralPath() + "," + userId;
        }
        return referrerId + "," + userId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean editUserInfo(AdminUserEditDTO editDTO) {
        log.info("管理后台编辑用户信息: {}", editDTO);

        User user = this.getById(editDTO.getUserId());
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND.code(), ErrorCode.USER_NOT_FOUND.msg());
        }

        // 验证邮箱唤一性（如果修改了邮箱）
        if (editDTO.getEmail() != null && !editDTO.getEmail().equals(user.getEmail())) {
            User existingUser = this.getOne(new LambdaQueryWrapper<User>()
                    .eq(User::getEmail, editDTO.getEmail())
                    .ne(User::getId, editDTO.getUserId()));
            if (existingUser != null) {
                throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS.code(), ErrorCode.EMAIL_ALREADY_EXISTS.msg());
            }
        }

        // 验证手机号唤一性（如果修改了手机号）
        if (editDTO.getPhone() != null && !editDTO.getPhone().equals(user.getPhone())) {
            User existingUser = this.getOne(new LambdaQueryWrapper<User>()
                    .eq(User::getPhone, editDTO.getPhone())
                    .ne(User::getId, editDTO.getUserId()));
            if (existingUser != null) {
                throw new BusinessException(ErrorCode.PHONE_ALREADY_EXISTS.code(), ErrorCode.PHONE_ALREADY_EXISTS.msg());
            }
        }

        // 更新用户信息
        boolean needUpdate = false;
        
        if (editDTO.getNickname() != null && !editDTO.getNickname().equals(user.getNickname())) {
            user.setNickname(editDTO.getNickname());
            needUpdate = true;
        }
        
        if (editDTO.getEmail() != null && !editDTO.getEmail().equals(user.getEmail())) {
            user.setEmail(editDTO.getEmail());
            needUpdate = true;
        }
        
        if (editDTO.getPhone() != null && !editDTO.getPhone().equals(user.getPhone())) {
            user.setPhone(editDTO.getPhone());
            needUpdate = true;
        }
        
        if (editDTO.getGender() != null && !editDTO.getGender().equals(user.getGender())) {
            user.setGender(editDTO.getGender());
            needUpdate = true;
        }

        if (!needUpdate) {
            return true; // 没有需要更新的字段
        }

        user.setUpdateTime(LocalDateTime.now());
        
        boolean success = this.updateById(user);
        if (success) {
            log.info("用户信息编辑成功: userId={}, reason={}", 
                    editDTO.getUserId(), editDTO.getReason());
        }
        
        return success;
    }

    @Override
    public Map<String, Object> getUserStatistics() {
        log.info("管理后台查询用户统计信息");

        Map<String, Object> result = new HashMap<>();
        
        // 总用户数
        long totalUsers = this.count();
        
        // 活跃用户数（状态为1）
        long activeUsers = this.count(new LambdaQueryWrapper<User>().eq(User::getStatus, 1));
        
        // 禁用用户数
        long disabledUsers = this.count(new LambdaQueryWrapper<User>().eq(User::getStatus, 0));
        
        // 今日新增用户
        LocalDateTime today = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0).withNano(0);
        long todayNewUsers = this.count(new LambdaQueryWrapper<User>().ge(User::getCreateTime, today));
        
        // 本月新增用户
        LocalDateTime monthStart = LocalDateTime.now().withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0).withNano(0);
        long monthNewUsers = this.count(new LambdaQueryWrapper<User>().ge(User::getCreateTime, monthStart));

        result.put("totalUsers", totalUsers);
        result.put("activeUsers", activeUsers);
        result.put("disabledUsers", disabledUsers);
        result.put("todayNewUsers", todayNewUsers);
        result.put("monthNewUsers", monthNewUsers);
        result.put("activeRate", totalUsers > 0 ? String.format("%.1f%%", (double) activeUsers / totalUsers * 100) : "0.0%");

        return result;
    }

    @Override
    public Map<String, Object> getUserRegistrationTrend(int days) {
        log.info("管理后台查询用户注册趋势: days={}", days);

        Map<String, Object> result = new HashMap<>();
        List<String> dates = new ArrayList<>();
        List<Long> counts = new ArrayList<>();

        LocalDateTime endDate = LocalDateTime.now().withHour(23).withMinute(59).withSecond(59);
        
        for (int i = days - 1; i >= 0; i--) {
            LocalDateTime dayStart = endDate.minusDays(i).withHour(0).withMinute(0).withSecond(0).withNano(0);
            LocalDateTime dayEnd = endDate.minusDays(i).withHour(23).withMinute(59).withSecond(59);
            
            long count = this.count(new LambdaQueryWrapper<User>()
                    .ge(User::getCreateTime, dayStart)
                    .le(User::getCreateTime, dayEnd));
            
            dates.add(dayStart.format(DateTimeFormatter.ofPattern("MM-dd")));
            counts.add(count);
        }

        result.put("dates", dates);
        result.put("counts", counts);
        
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteUser(Long userId) {
        log.info("管理后台删除用户: userId={}", userId);

        User user = this.getById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND.code(), ErrorCode.USER_NOT_FOUND.msg());
        }

        // 不能删除管理员账户
        if ("admin".equals(user.getUsername())) {
            throw new BusinessException(ErrorCode.CANNOT_DELETE_ADMIN.code(), ErrorCode.CANNOT_DELETE_ADMIN.msg());
        }

        // 关键：删除时清空openid和unionid，避免微信再次注册时唯一性冲突
        user.setOpenid(null);
        user.setUnionid(null);
        user.setPhone(null); // 同时清空手机号，避免手机号冲突
        user.setEmail(null); // 同时清空邮箱，避免邮箱冲突
        user.setUpdateTime(LocalDateTime.now());

        // 先更新openid等字段为null
        boolean updated = this.updateById(user);
        if (!updated) {
            log.error("清空用户唯一标识失败: userId={}", userId);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR.code(), "删除用户失败");
        }

        // 再执行逻辑删除（MyBatis-Plus会自动设置deleted=1）
        boolean deleted = this.removeById(userId);
        if (deleted) {
            log.info("用户删除成功（已清空openid/unionid/phone/email）: userId={}", userId);
        }

        return deleted;
    }

    /**
     * 转换User实体为AdminUserDTO（单条场景，头像逐条解析）
     */
    private AdminUserDTO convertToDTO(User user) {
        return convertToDTO(user, null);
    }

    /**
     * 转换User实体为AdminUserDTO
     *
     * @param avatarUrlMap 批量预解析的头像访问地址（文档ID -> URL）；传 null 时逐条查询文档表（单条详情场景）
     */
    private AdminUserDTO convertToDTO(User user, Map<Long, String> avatarUrlMap) {
        AdminUserDTO dto = new AdminUserDTO();
        BeanUtils.copyProperties(user, dto);

        if (avatarUrlMap != null) {
            // 列表场景：使用批量预解析结果，避免逐行查询文档表
            if (user.getAvatarDocId() != null) {
                String url = avatarUrlMap.get(user.getAvatarDocId());
                if (StringUtils.hasText(url)) {
                    dto.setAvatarUrl(url);
                }
            }
        } else if (user.getAvatarDocId() != null) {
            String url = sysDocService.resolveAccessUrl(sysDocService.getById(user.getAvatarDocId()));
            if (StringUtils.hasText(url)) {
                dto.setAvatarUrl(url);
            }
        }
        
        // 状态文本
        dto.setStatusText(user.getStatus() == 1 ? "启用" : "禁用");
        
        // 性别文本
        switch (user.getGender()) {
            case 1:
                dto.setGenderText("男");
                break;
            case 2:
                dto.setGenderText("女");
                break;
            default:
                dto.setGenderText("未知");
                break;
        }
        
        // 格式化时间
        if (user.getCreateTime() != null) {
            dto.setCreateTime(user.getCreateTime().format(FORMATTER));
        }
        if (user.getUpdateTime() != null) {
            dto.setUpdateTime(user.getUpdateTime().format(FORMATTER));
        }
        
        return dto;
    }

    private void applyPopularity(AdminUserDTO dto, ShopPopularityDTO popularity) {
        if (dto == null || popularity == null) {
            return;
        }
        dto.setShopId(popularity.getShopId());
        dto.setShopName(popularity.getShopName());
        dto.setShopLogo(popularity.getShopLogo());
        dto.setBaseVisitCount(popularity.getBaseVisitCount());
        dto.setEffectiveBaseVisitCount(popularity.getEffectiveBaseVisitCount());
        dto.setRealVisitCount(popularity.getRealVisitCount());
        dto.setCurrentPopularity(popularity.getCurrentPopularity());
        dto.setFollowsGlobalBase(popularity.getFollowsGlobalBase());
    }
}
