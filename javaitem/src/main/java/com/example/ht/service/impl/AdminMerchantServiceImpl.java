package com.example.ht.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.common.ErrorCode;
import com.example.ht.common.PageResult;
import com.example.ht.dto.AdminMerchantDTO;
import com.example.ht.dto.AdminMerchantProfileUpdateDTO;
import com.example.ht.dto.AdminMerchantQueryDTO;
import com.example.ht.dto.AdminMerchantUpdateDTO;
import com.example.ht.user.entity.User;
import com.example.ht.exception.BusinessException;
import com.example.ht.onboard.entity.MerchantOnboard;
import com.example.ht.onboard.mapper.MerchantOnboardMapper;
import com.example.ht.service.AdminMerchantService;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.user.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 管理后台商家管理Service实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Service
@Slf4j
public class AdminMerchantServiceImpl extends ServiceImpl<MerchantOnboardMapper, MerchantOnboard> implements AdminMerchantService {

    private static final SimpleDateFormat FORMATTER = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    /**
     * 逻辑删除的商家标记：进件记录 status 置为该值，getMerchantList 查询时排除。
     * 进件表没有 deleted 列（MerchantOnboard.java 字段清单），故用 status 语义位标记，
     * 与既有 status 取值（pending/approved/rejected）不冲突。
     */
    private static final String MERCHANT_STATUS_DELETED = "deleted";

    @Autowired
    private UserService userService;

    @Autowired
    private ShopInfoMapper shopInfoMapper;

    @Override
    public PageResult<AdminMerchantDTO> getMerchantList(AdminMerchantQueryDTO queryDTO) {
        log.info("管理后台查询商家列表: {}", queryDTO);

        // 构建查询条件
        LambdaQueryWrapper<MerchantOnboard> wrapper = new LambdaQueryWrapper<>();

        // 已逻辑删除的商家（DELETE /admin/merchant/{merchantId} 会置 status=deleted）不再出现在列表中
        wrapper.ne(MerchantOnboard::getStatus, MERCHANT_STATUS_DELETED);
        
        // 关键词搜索
        if (StringUtils.hasText(queryDTO.getKeyword())) {
            wrapper.and(w -> w.like(MerchantOnboard::getApplyNo, queryDTO.getKeyword())
                    .or().like(MerchantOnboard::getMerchantName, queryDTO.getKeyword())
                    .or().like(MerchantOnboard::getShortName, queryDTO.getKeyword()));
        }
        
        // 申请单号搜索
        if (StringUtils.hasText(queryDTO.getApplyNo())) {
            wrapper.like(MerchantOnboard::getApplyNo, queryDTO.getApplyNo());
        }
        
        // 用户筛选
        if (queryDTO.getUserId() != null) {
            wrapper.eq(MerchantOnboard::getUserId, queryDTO.getUserId());
        }
        
        // 商户类型筛选
        if (StringUtils.hasText(queryDTO.getMerchantType())) {
            wrapper.eq(MerchantOnboard::getMerchantType, queryDTO.getMerchantType());
        }
        
        // 状态筛选
        if (StringUtils.hasText(queryDTO.getStatus())) {
            wrapper.eq(MerchantOnboard::getStatus, queryDTO.getStatus());
        }
        
        // 地区筛选
        if (StringUtils.hasText(queryDTO.getProvince())) {
            wrapper.eq(MerchantOnboard::getProvince, queryDTO.getProvince());
        }
        if (StringUtils.hasText(queryDTO.getCity())) {
            wrapper.eq(MerchantOnboard::getCity, queryDTO.getCity());
        }
        
        // 时间范围
        if (StringUtils.hasText(queryDTO.getStartTime())) {
            try {
                Date startDate = FORMATTER.parse(queryDTO.getStartTime() + " 00:00:00");
                wrapper.ge(MerchantOnboard::getCreateTime, startDate);
            } catch (Exception e) {
                log.warn("解析开始时间失败: {}", queryDTO.getStartTime(), e);
            }
        }
        if (StringUtils.hasText(queryDTO.getEndTime())) {
            try {
                Date endDate = FORMATTER.parse(queryDTO.getEndTime() + " 23:59:59");
                wrapper.le(MerchantOnboard::getCreateTime, endDate);
            } catch (Exception e) {
                log.warn("解析结束时间失败: {}", queryDTO.getEndTime(), e);
            }
        }
        
        // 排序
        if ("create_time".equals(queryDTO.getSortField())) {
            if ("asc".equals(queryDTO.getSortDirection())) {
                wrapper.orderByAsc(MerchantOnboard::getCreateTime);
            } else {
                wrapper.orderByDesc(MerchantOnboard::getCreateTime);
            }
        } else if ("update_time".equals(queryDTO.getSortField())) {
            if ("asc".equals(queryDTO.getSortDirection())) {
                wrapper.orderByAsc(MerchantOnboard::getUpdateTime);
            } else {
                wrapper.orderByDesc(MerchantOnboard::getUpdateTime);
            }
        } else {
            wrapper.orderByDesc(MerchantOnboard::getCreateTime);
        }

        // 分页查询
        Page<MerchantOnboard> page = new Page<>(queryDTO.getPage(), queryDTO.getSize());
        IPage<MerchantOnboard> result = this.page(page, wrapper);

        // 转换为DTO
        List<AdminMerchantDTO> dtoList = new ArrayList<>();
        for (MerchantOnboard merchant : result.getRecords()) {
            AdminMerchantDTO dto = convertToDTO(merchant);
            dtoList.add(dto);
        }

        return new PageResult<>(dtoList, result.getTotal(), queryDTO.getPage(), queryDTO.getSize());
    }

    @Override
    public AdminMerchantDTO getMerchantDetail(Long merchantId) {
        log.info("管理后台查询商家详情: merchantId={}", merchantId);

        MerchantOnboard merchant = this.getById(merchantId);
        if (merchant == null) {
            throw new BusinessException(404, "商家不存在");
        }

        return convertToDTO(merchant);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean reviewMerchant(AdminMerchantUpdateDTO updateDTO) {
        log.info("管理后台审核商家进件: {}", updateDTO);

        MerchantOnboard merchant = this.getById(updateDTO.getId());
        if (merchant == null) {
            throw new BusinessException(404, "商家不存在");
        }

        // 检查状态
        if ("approved".equals(merchant.getStatus()) || "rejected".equals(merchant.getStatus())) {
            throw new BusinessException(400, "该申请已审核，无法重复审核");
        }

        merchant.setStatus(updateDTO.getStatus());
        merchant.setUpdateTime(new Date());
        
        // 如果是拒绝，设置拒绝原因
        if ("rejected".equals(updateDTO.getStatus())) {
            if (!StringUtils.hasText(updateDTO.getRejectReason())) {
                throw new BusinessException(400, "拒绝时必须填写拒绝原因");
            }
            merchant.setRejectReason(updateDTO.getRejectReason());
        }
        
        boolean success = this.updateById(merchant);
        if (success) {
            log.info("商家进件审核成功: merchantId={}, status={}, reason={}", 
                    updateDTO.getId(), updateDTO.getStatus(), updateDTO.getReason());
        }
        
        return success;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateMerchantProfile(Long merchantId, AdminMerchantProfileUpdateDTO updateDTO) {
        log.info("管理后台编辑商家资料: merchantId={}, dto={}", merchantId, updateDTO);

        MerchantOnboard merchant = this.getById(merchantId);
        if (merchant == null) {
            throw new BusinessException(404, "商家不存在");
        }

        // 控制器允许空 body（@RequestBody(required=false)），此处归一化为空 DTO，避免下游判空分支散落
        if (updateDTO == null) {
            updateDTO = new AdminMerchantProfileUpdateDTO();
        }

        boolean success = false;

        // 1) 进件表：地址（编辑对话框的「地址」字段）
        if (StringUtils.hasText(updateDTO.getAddress())
                && !updateDTO.getAddress().equals(merchant.getAddress())) {
            merchant.setAddress(updateDTO.getAddress().trim());
            merchant.setUpdateTime(new Date());
            success = this.updateById(merchant) || success;
        }

        // 2) 用户表：手机号/邮箱/头像/昵称/状态
        User user = merchant.getUserId() == null ? null : userService.getById(merchant.getUserId());
        boolean needUserUpdate = false;
        if (user == null) {
            if (hasUserProfileField(updateDTO)) {
                throw new BusinessException(ErrorCode.USER_NOT_FOUND.code(),
                        "该商家未关联有效用户（sys_user），无法编辑用户资料");
            }
        } else {
            // 手机号：唯一性校验口径与 AdminUserServiceImpl#editUserInfo:488-496 一致
            if (StringUtils.hasText(updateDTO.getPhone()) && !updateDTO.getPhone().equals(user.getPhone())) {
                User exists = userService.getOne(new LambdaQueryWrapper<User>()
                        .eq(User::getPhone, updateDTO.getPhone())
                        .ne(User::getId, user.getId()));
                if (exists != null) {
                    throw new BusinessException(ErrorCode.PHONE_ALREADY_EXISTS.code(),
                            ErrorCode.PHONE_ALREADY_EXISTS.msg());
                }
                user.setPhone(updateDTO.getPhone().trim());
                needUserUpdate = true;
            }

            // 邮箱：同上
            if (StringUtils.hasText(updateDTO.getEmail()) && !updateDTO.getEmail().equals(user.getEmail())) {
                User exists = userService.getOne(new LambdaQueryWrapper<User>()
                        .eq(User::getEmail, updateDTO.getEmail())
                        .ne(User::getId, user.getId()));
                if (exists != null) {
                    throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS.code(),
                            ErrorCode.EMAIL_ALREADY_EXISTS.msg());
                }
                user.setEmail(updateDTO.getEmail().trim());
                needUserUpdate = true;
            }

            // 头像：写 sys_user.avatar_url（以及与之配套的 avatar_name）
            if (StringUtils.hasText(updateDTO.getAvatar()) && !updateDTO.getAvatar().equals(user.getAvatarUrl())) {
                String avatarUrl = updateDTO.getAvatar().trim();
                user.setAvatarUrl(avatarUrl);
                String fileName = lastPathSegment(avatarUrl);
                if (fileName != null) {
                    user.setAvatarName(fileName);
                }
                needUserUpdate = true;
            }

            // 昵称：管理端提交的 key 是 nickName（由 DTO 的 setNickName 别名并入 nickname），username 不在后台编辑范围
            String nickname = updateDTO.getNickname();
            if (StringUtils.hasText(nickname) && !nickname.equals(user.getNickname())) {
                user.setNickname(nickname.trim());
                needUserUpdate = true;
            }

            // 状态：管理端传中文「正常/禁用」（index.vue:137-140、:477），映射到 sys_user.status 1/0
            Integer status = parseUserStatus(updateDTO.getStatus());
            if (status != null && !status.equals(user.getStatus())) {
                user.setStatus(status);
                needUserUpdate = true;
            }

            if (needUserUpdate) {
                user.setUpdateTime(LocalDateTime.now());
                success = userService.updateById(user) || success;
            }
        }

        // 3) 店铺表：店铺名称/店铺头像（前端编辑对话框的 shopName/shopAvatar 字段）
        if (user != null) {
            boolean needShopUpdate = StringUtils.hasText(updateDTO.getShopName())
                    || StringUtils.hasText(updateDTO.getShopAvatar());
            if (needShopUpdate) {
                List<ShopInfo> shops = shopInfoMapper.selectList(new LambdaQueryWrapper<ShopInfo>()
                        .eq(ShopInfo::getUserId, user.getId())
                        .orderByAsc(ShopInfo::getId));
                if (shops == null || shops.isEmpty()) {
                    log.warn("该商家用户没有 shop_info 记录，店铺名称/头像未落库: userId={}", user.getId());
                } else {
                    ShopInfo shop = shops.get(0);
                    boolean needUpdate = false;
                    if (StringUtils.hasText(updateDTO.getShopName())
                            && !updateDTO.getShopName().equals(shop.getShopName())) {
                        shop.setShopName(updateDTO.getShopName().trim());
                        needUpdate = true;
                    }
                    if (StringUtils.hasText(updateDTO.getShopAvatar())
                            && !updateDTO.getShopAvatar().equals(shop.getShopLogo())) {
                        shop.setShopLogo(updateDTO.getShopAvatar().trim());
                        needUpdate = true;
                    }
                    if (needUpdate) {
                        shop.setUpdateTime(new Date());
                        success = shopInfoMapper.updateById(shop) > 0 || success;
                    }
                }
            }
        }

        log.info("商家资料编辑完成: merchantId={}, userId={}, statusReason={}, 结果={}",
                merchantId, merchant.getUserId(),
                updateDTO == null ? null : updateDTO.getStatusReason(), success);
        return success;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteMerchant(Long merchantId) {
        log.info("管理后台删除商家（逻辑删除）: merchantId={}", merchantId);

        MerchantOnboard merchant = this.getById(merchantId);
        if (merchant == null) {
            throw new BusinessException(404, "商家不存在");
        }

        // 1) 绑定用户：与 AdminUserServiceImpl#deleteUser:599-633 完全同口径
        //    （清空 openid/unionid/phone/email，再 removeById 由 @TableLogic 置 deleted=1），不物理删除
        if (merchant.getUserId() != null) {
            User user = userService.getById(merchant.getUserId());
            if (user != null) {
                if ("admin".equals(user.getUsername())) {
                    throw new BusinessException(ErrorCode.CANNOT_DELETE_ADMIN.code(),
                            ErrorCode.CANNOT_DELETE_ADMIN.msg());
                }
                user.setOpenid(null);
                user.setUnionid(null);
                user.setPhone(null);
                user.setEmail(null);
                user.setUpdateTime(LocalDateTime.now());
                userService.updateById(user);
                userService.removeById(user.getId());
                log.info("商家绑定用户已逻辑删除: merchantId={}, userId={}", merchantId, user.getId());
            } else {
                log.warn("商家绑定用户不存在，仅标记进件记录: merchantId={}, userId={}",
                        merchantId, merchant.getUserId());
            }
        }

        // 2) 进件记录：不物理删除，标记 status=deleted（列表查询排除该状态）
        merchant.setStatus(MERCHANT_STATUS_DELETED);
        merchant.setStatusChangeTime(new Date());
        merchant.setUpdateTime(new Date());
        boolean success = this.updateById(merchant);
        log.info("商家进件记录已标记删除: merchantId={}, 结果={}", merchantId, success);
        return success;
    }

    /** 是否提交了需要落到 sys_user 的资料字段 */
    private boolean hasUserProfileField(AdminMerchantProfileUpdateDTO updateDTO) {
        if (updateDTO == null) {
            return false;
        }
        return StringUtils.hasText(updateDTO.getPhone())
                || StringUtils.hasText(updateDTO.getEmail())
                || StringUtils.hasText(updateDTO.getAvatar())
                || StringUtils.hasText(updateDTO.getNickname())
                || StringUtils.hasText(updateDTO.getStatus());
    }

    /**
     * 解析管理端提交的状态文本为 sys_user.status：
     * 「正常」/「启用」/"1" → 1；「禁用」/"0" → 0；空或非法值 → null（不改动）
     */
    private Integer parseUserStatus(String status) {
        if (!StringUtils.hasText(status)) {
            return null;
        }
        String value = status.trim();
        if ("正常".equals(value) || "启用".equals(value) || "1".equals(value)) {
            return 1;
        }
        if ("禁用".equals(value) || "停用".equals(value) || "0".equals(value)) {
            return 0;
        }
        log.warn("无法识别的商家状态值，忽略状态变更: status={}", status);
        return null;
    }

    /** 取URL最后一段作为文件名；无有效文件名时返回 null */
    private String lastPathSegment(String url) {
        if (!StringUtils.hasText(url)) {
            return null;
        }
        String normalized = url.trim().replace("\\", "/");
        int idx = normalized.lastIndexOf('/');
        String name = idx >= 0 ? normalized.substring(idx + 1) : normalized;
        if (!StringUtils.hasText(name) || name.contains("?") || !name.contains(".")) {
            return null;
        }
        return name;
    }

    @Override
    public Map<String, Object> getMerchantStatistics() {
        log.info("管理后台查询商家统计信息");

        Map<String, Object> result = new HashMap<>();
        
        // 总商家数
        long totalMerchants = this.count();
        
        // 待审核商家数
        long pendingMerchants = this.count(new LambdaQueryWrapper<MerchantOnboard>().eq(MerchantOnboard::getStatus, "pending"));
        
        // 已通过商家数
        long approvedMerchants = this.count(new LambdaQueryWrapper<MerchantOnboard>().eq(MerchantOnboard::getStatus, "approved"));
        
        // 已拒绝商家数
        long rejectedMerchants = this.count(new LambdaQueryWrapper<MerchantOnboard>().eq(MerchantOnboard::getStatus, "rejected"));
        
        // 今日新增申请
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);
        long todayApplications = this.count(new LambdaQueryWrapper<MerchantOnboard>().ge(MerchantOnboard::getCreateTime, today.getTime()));
        
        // 本月新增申请
        Calendar monthStart = Calendar.getInstance();
        monthStart.set(Calendar.DAY_OF_MONTH, 1);
        monthStart.set(Calendar.HOUR_OF_DAY, 0);
        monthStart.set(Calendar.MINUTE, 0);
        monthStart.set(Calendar.SECOND, 0);
        monthStart.set(Calendar.MILLISECOND, 0);
        long monthApplications = this.count(new LambdaQueryWrapper<MerchantOnboard>().ge(MerchantOnboard::getCreateTime, monthStart.getTime()));

        result.put("totalMerchants", totalMerchants);
        result.put("pendingMerchants", pendingMerchants);
        result.put("approvedMerchants", approvedMerchants);
        result.put("rejectedMerchants", rejectedMerchants);
        result.put("todayApplications", todayApplications);
        result.put("monthApplications", monthApplications);
        result.put("approvalRate", totalMerchants > 0 ? String.format("%.1f%%", (double) approvedMerchants / totalMerchants * 100) : "0%");

        return result;
    }

    @Override
    public Map<String, Object> getMerchantStatusStatistics() {
        log.info("管理后台查询商家状态统计");

        Map<String, Object> result = new HashMap<>();
        List<Map<String, Object>> statusList = new ArrayList<>();

        // 各状态商家数量
        String[] statuses = {"pending", "approved", "rejected"};
        String[] statusNames = {"待审核", "已通过", "已拒绝"};
        
        for (int i = 0; i < statuses.length; i++) {
            long count = this.count(new LambdaQueryWrapper<MerchantOnboard>().eq(MerchantOnboard::getStatus, statuses[i]));
            
            Map<String, Object> statusMap = new HashMap<>();
            statusMap.put("status", statuses[i]);
            statusMap.put("statusName", statusNames[i]);
            statusMap.put("count", count);
            statusList.add(statusMap);
        }

        result.put("statusList", statusList);
        
        return result;
    }

    @Override
    public Map<String, Object> getMerchantOnboardTrend(int days) {
        log.info("管理后台查询商家进件趋势: days={}", days);

        Map<String, Object> result = new HashMap<>();
        List<String> dates = new ArrayList<>();
        List<Long> counts = new ArrayList<>();

        Calendar endDate = Calendar.getInstance();
        endDate.set(Calendar.HOUR_OF_DAY, 23);
        endDate.set(Calendar.MINUTE, 59);
        endDate.set(Calendar.SECOND, 59);
        
        for (int i = days - 1; i >= 0; i--) {
            Calendar dayStart = Calendar.getInstance();
            dayStart.setTime(endDate.getTime());
            dayStart.add(Calendar.DAY_OF_MONTH, -i);
            dayStart.set(Calendar.HOUR_OF_DAY, 0);
            dayStart.set(Calendar.MINUTE, 0);
            dayStart.set(Calendar.SECOND, 0);
            dayStart.set(Calendar.MILLISECOND, 0);
            
            Calendar dayEnd = Calendar.getInstance();
            dayEnd.setTime(dayStart.getTime());
            dayEnd.set(Calendar.HOUR_OF_DAY, 23);
            dayEnd.set(Calendar.MINUTE, 59);
            dayEnd.set(Calendar.SECOND, 59);
            
            long count = this.count(new LambdaQueryWrapper<MerchantOnboard>()
                    .ge(MerchantOnboard::getCreateTime, dayStart.getTime())
                    .le(MerchantOnboard::getCreateTime, dayEnd.getTime()));
            
            SimpleDateFormat dateFormat = new SimpleDateFormat("MM-dd");
            dates.add(dateFormat.format(dayStart.getTime()));
            counts.add(count);
        }

        result.put("dates", dates);
        result.put("counts", counts);
        
        return result;
    }

    /**
     * 转换MerchantOnboard实体为AdminMerchantDTO
     */
    private AdminMerchantDTO convertToDTO(MerchantOnboard merchant) {
        AdminMerchantDTO dto = new AdminMerchantDTO();
        BeanUtils.copyProperties(merchant, dto);
        
        // 查询用户昵称
        if (merchant.getUserId() != null) {
            User user = userService.getById(merchant.getUserId());
            if (user != null) {
                dto.setUserNickname(user.getNickname());
            }
        }
        
        // 状态文本
        switch (merchant.getStatus()) {
            case "pending":
                dto.setStatusText("待审核");
                break;
            case "approved":
                dto.setStatusText("已通过");
                break;
            case "rejected":
                dto.setStatusText("已拒绝");
                break;
            default:
                dto.setStatusText("未知");
                break;
        }
        
        // 完整地址
        StringBuilder fullAddress = new StringBuilder();
        if (StringUtils.hasText(merchant.getProvince())) {
            fullAddress.append(merchant.getProvince());
        }
        if (StringUtils.hasText(merchant.getCity())) {
            fullAddress.append(merchant.getCity());
        }
        if (StringUtils.hasText(merchant.getDistrict())) {
            fullAddress.append(merchant.getDistrict());
        }
        if (StringUtils.hasText(merchant.getAddress())) {
            fullAddress.append(merchant.getAddress());
        }
        dto.setFullAddress(fullAddress.toString());
        
        // 格式化时间
        if (merchant.getCreateTime() != null) {
            dto.setCreateTime(FORMATTER.format(merchant.getCreateTime()));
        }
        if (merchant.getUpdateTime() != null) {
            dto.setUpdateTime(FORMATTER.format(merchant.getUpdateTime()));
        }
        
        return dto;
    }
}