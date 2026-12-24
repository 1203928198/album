package com.example.ht.user.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.exception.BusinessException;
import com.example.ht.common.ErrorCode;
import com.example.ht.user.cache.UserInfoCacheService;
import com.example.ht.user.dto.PriceMarkupRuleDTO;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.UserService;
import com.example.ht.user.service.WeChatService;
import com.example.ht.wxsms.service.WeChatSmsService;
import com.example.ht.util.DiceBearUtil;

import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.regex.Pattern;


/**
 * 用户Service实现类
 *
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final UserInfoCacheService userInfoCacheService;
    private final WeChatSmsService weChatSmsService;
    private final WeChatService weChatService;
    private final com.example.ht.sms.service.SmsService smsService;
    private final DiceBearUtil diceBearUtil;

    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{4,20}$");

    @Override
    public User findByUsername(String username) {
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", username);
        return this.getOne(queryWrapper);
    }

    @Override
    public boolean register(User user) {
        // 检查用户名是否已存在
        if (findByUsername(user.getUsername()) != null) {
            return false;
        }

        // 加密密码
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setStatus(1); // 默认启用

        // 未设置头像时生成默认头像
        if (StrUtil.isBlank(user.getAvatarUrl())) {
            user.setAvatarUrl(diceBearUtil.userAvatar(user.getUsername()));
        }

        return this.save(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updatePassword(Long userId, String newPassword, String code) {
        log.info("[修改密码] 开始修改密码，用户ID: {}", userId);

        // 获取用户信息
        User user = this.getById(userId);
        if (user == null) {
            log.warn("[修改密码] 用户不存在，用户ID: {}", userId);
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        // 验证验证码（如果有手机号，支持 GRACE 免验证）
        if (user.getPhone() != null && !user.getPhone().isEmpty()) {
            if (!"GRACE".equals(code)) {
                boolean codeValid = smsService.verifyCode(user.getPhone(), code, "CHANGE_PASSWORD");
                if (!codeValid) {
                    log.warn("[修改密码] 验证码错误，用户ID: {}, 手机号: {}", userId, user.getPhone());
                    throw new BusinessException(ErrorCode.ERROR, "验证码错误或已过期");
                }
            } else {
                log.info("[修改密码] 使用免验证模式，用户 ID: {}", userId);
            }
        }

//        // 验证当前密码
//        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
//            log.warn("[修改密码] 当前密码错误，用户ID: {}", userId);
//            throw new BusinessException(ErrorCode.ERROR, "当前密码错误");
//        }
//
//        // 检查新密码是否与当前密码相同
//        if (passwordEncoder.matches(newPassword, user.getPassword())) {
//            log.warn("[修改密码] 新密码与当前密码相同，用户ID: {}", userId);
//            throw new BusinessException(ErrorCode.ERROR, "新密码不能与当前密码相同");
//        }

        // 验证新密码强度
        if (newPassword.length() < 6 || newPassword.length() > 20) {
            log.warn("[修改密码] 新密码长度不符合要求，用户ID: {}", userId);
            throw new BusinessException(ErrorCode.ERROR, "密码长度必须在6-20位之间");
        }

        // 加密新密码并更新
        user.setPassword(passwordEncoder.encode(newPassword));
        boolean result = this.updateById(user);

        if (result) {
            log.info("[修改密码] 密码修改成功，用户ID: {}", userId);
        } else {
            log.error("[修改密码] 密码修改失败，用户ID: {}", userId);
        }

        return result;
    }

    @Override
    public boolean verifyCurrentPassword(Long userId, String password) {
        User user = this.getById(userId);
        if (user == null) {
            return false;
        }
        return passwordEncoder.matches(password, user.getPassword());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updatePhone(Long userId, String newPhone, String code) {
        log.info("[更换手机号] 开始更换手机号，用户ID: {}, 新手机号: {}", userId, newPhone);

        // 1. 验证手机号格式
        if (!PHONE_PATTERN.matcher(newPhone).matches()) {
            throw new BusinessException(ErrorCode.ERROR, "手机号格式不正确");
        }
        // 2. 获取用户信息
        User user = this.getById(userId);
        if (user == null) {
            log.warn("[更换手机号] 用户不存在，用户 ID: {}", userId);
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        // 3. 检查新旧手机号是否相同
        if (newPhone.equals(user.getPhone())) {
            log.warn("[更换手机号] 新手机号与当前手机号相同，用户 ID: {}", userId);
            throw new BusinessException(ErrorCode.ERROR, "新手机号不能与当前手机号相同");
        }

        // 4. 检查新手机号是否已被使用
        User existingUser = findByPhone(newPhone);
        if (existingUser != null && !existingUser.getId().equals(userId)) {
            log.warn("[更换手机号] 手机号已被其他用户使用，手机号：{}", newPhone);
            throw new BusinessException(ErrorCode.ERROR, "该手机号已被使用");
        }

        // 5. 验证老手机号的验证码（支持 GRACE 免验证）
        if (!"GRACE".equals(code)) {
            // 验证老手机号的验证码
            if (user.getPhone() != null && !user.getPhone().isEmpty()) {
                boolean codeValid = smsService.verifyCode(user.getPhone(), code, "CHANGE_PHONE");
                if (!codeValid) {
                    log.warn("[更换手机号] 验证码错误，老手机号：{}, 验证码：{}", user.getPhone(), code);
                    throw new BusinessException(ErrorCode.ERROR, "验证码错误或已过期");
                }
            } else {
                log.warn("[更换手机号] 用户未绑定手机号，无法验证身份，用户 ID: {}", userId);
                throw new BusinessException(ErrorCode.ERROR, "请先绑定手机号");
            }
        } else {
            log.info("[更换手机号] 使用免验证模式，用户 ID: {}", userId);
        }

        // 6. 更新手机号
        user.setPhone(newPhone);
        boolean result = this.updateById(user);

        if (result) {
            log.info("[更换手机号] 手机号更换成功，用户ID: {}, 新手机号: {}", userId, newPhone);
        } else {
            log.error("[更换手机号] 手机号更换失败，用户ID: {}", userId);
        }

        return result;
    }

    @Override
    public User findByPhone(String phone) {
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("phone", phone);
        return this.getOne(queryWrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setAlbumPassword(Long userId, String password, Integer visibility) {
        log.info("[设置相册密码] 开始设置相册密码，用户ID: {}, 可见性: {}", userId, visibility);

        // 获取用户信息
        User user = this.getById(userId);
        if (user == null) {
            log.warn("[设置相册密码] 用户不存在，用户ID: {}", userId);
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        // 验证密码格式
        if (!password.matches("^\\d{4,6}$")) {
            throw new BusinessException(ErrorCode.ERROR, "相册密码必须是4-6位数字");
        }

        // 加密密码
        String encryptedPassword = passwordEncoder.encode(password);

        // 更新用户相册设置
        user.setAlbumPassword(encryptedPassword);
        user.setAlbumVisibility(visibility);
        boolean result = this.updateById(user);

        if (result) {
            log.info("[设置相册密码] 相册密码设置成功，用户ID: {}", userId);
        } else {
            log.error("[设置相册密码] 相册密码设置失败，用户ID: {}", userId);
        }

        return result;
    }

    @Override
    public boolean verifyAlbumPassword(Long userId, String password) {
        log.info("[验证相册密码] 开始验证相册密码，用户ID: {}", userId);

        // 获取用户信息
        User user = this.getById(userId);
        if (user == null) {
            log.warn("[验证相册密码] 用户不存在，用户ID: {}", userId);
            return false;
        }

        // 检查是否设置了密码
        if (user.getAlbumPassword() == null || user.getAlbumPassword().isEmpty()) {
            log.warn("[验证相册密码] 用户未设置相册密码，用户ID: {}", userId);
            return false;
        }

        // 验证密码
        boolean matches = passwordEncoder.matches(password, user.getAlbumPassword());
        log.info("[验证相册密码] 密码验证结果: {}, 用户ID: {}", matches, userId);

        return matches;
    }

    @Override
    public Integer getAlbumVisibility(Long userId) {
        User user = this.getById(userId);
        if (user == null) {
            log.warn("[获取相册可见性] 用户不存在，用户ID: {}", userId);
            return 0; // 默认返回公开可见
        }
        return user.getAlbumVisibility() != null ? user.getAlbumVisibility() : 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateAlbumVisibility(Long userId, Integer visibility) {
        log.info("[更新相册可见性] 开始更新，用户ID: {}, 可见性: {}", userId, visibility);

        // 验证可见性参数
        if (visibility != 0 && visibility != 1) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "可见性参数错误");
        }

        // 使用Mapper自定义SQL更新
        int updated;
        if (visibility == 0) {
            // 设置为公开并清空密码
            updated = userMapper.updateAlbumVisibilityAndClearPassword(userId, visibility);
        } else {
            // 只更新可见性
            updated = userMapper.updateAlbumVisibility(userId, visibility);
        }

        boolean result = updated > 0;

        if (result) {
            log.info("[更新相册可见性] 更新成功，用户ID: {}, 可见性: {}", userId, visibility);
        } else {
            log.warn("[更新相册可见性] 更新失败，用户ID: {}", userId);
        }

        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateUsername(Long userId, String newUsername, String code) {
        log.info("[修改登录账号] 开始，用户ID: {}, 新账号: {}, 验证码: {}", userId, newUsername, code);

        // 1. 验证用户是否存在
        User user = this.getById(userId);
        if (user == null) {
            log.warn("[修改登录账号] 用户不存在，用户ID: {}", userId);
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        // 2. 验证当前账号与新账号是否相同
        if (user.getUsername().equals(newUsername)) {
            log.warn("[修改登录账号] 新账号与当前账号相同，用户ID: {}, 账号: {}", userId, newUsername);
            throw new BusinessException(ErrorCode.ERROR, "新账号不能与当前账号相同");
        }

        // 3. 验证新账号格式
        if (!USERNAME_PATTERN.matcher(newUsername).matches()) {
            log.warn("[修改登录账号] 账号格式错误，账号: {}", newUsername);
            throw new BusinessException(ErrorCode.ERROR, "账号必须为4-20位的字母、数字或下划线");
        }

        // 4. 验证新账号是否已存在
        if (!isUsernameAvailable(newUsername)) {
            log.warn("[修改登录账号] 账号已存在，账号: {}", newUsername);
            throw new BusinessException(ErrorCode.ERROR, "该账号已被使用");
        }

        // 5. 检查用户是否有手机号
        if (user.getPhone() == null || user.getPhone().isEmpty()) {
            log.warn("[修改登录账号] 用户未绑定手机号，用户ID: {}", userId);
            throw new BusinessException(ErrorCode.ERROR, "请先绑定手机号");
        }

        // 6. 验证验证码（支持 GRACE 免验证）
        if (!"GRACE".equals(code)) {
            boolean codeValid = smsService.verifyCode(user.getPhone(), code, "CHANGE_USERNAME");
            if (!codeValid) {
                log.warn("[修改登录账号] 验证码错误，手机号：{}, 验证码：{}", user.getPhone(), code);
                throw new BusinessException(ErrorCode.ERROR, "验证码错误或已过期");
            }
        } else {
            log.info("[修改登录账号] 使用免验证模式，用户 ID: {}", userId);
        }


        // 7. 保存旧的账号用于日志记录
        String oldUsername = user.getUsername();

        // 7. 更新账号
        LambdaUpdateWrapper<User> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(User::getId, userId)
                .set(User::getUsername, newUsername)
                .set(User::getUpdateTime, LocalDateTime.now());

        boolean result = this.update(updateWrapper);

        if (result) {
            log.info("[修改登录账号] 成功，用户ID: {}, 旧账号: {}, 新账号: {}",
                    userId, oldUsername, newUsername);
        } else {
            log.error("[修改登录账号] 失败，用户ID: {}, 新账号: {}", userId, newUsername);
        }

        return result;
    }

    @Override
    public boolean isUsernameAvailable(String username) {
        log.debug("[检查用户名可用性] 检查用户名: {}", username);

        if (username == null || username.trim().isEmpty()) {
            return false;
        }

        // 验证用户名格式
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            return false;
        }

        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getUsername, username);
        User existingUser = this.getOne(queryWrapper);

        boolean available = existingUser == null;
        log.debug("[检查用户名可用性] 用户名: {}, 可用: {}", username, available);

        return available;
    }

    // 新增方法：发送修改密码验证码
    @Override
    public void sendChangePasswordCode(Long userId) {
        log.info("[发送修改密码验证码] 用户ID: {}", userId);

        User user = this.getById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        if (user.getPhone() == null || user.getPhone().isEmpty()) {
            throw new BusinessException(ErrorCode.ERROR, "请先绑定手机号");
        }

        //boolean success = weChatSmsService.sendVerifyCode(user.getPhone(), "CHANGE_PASSWORD");
        boolean success = smsService.sendVerifyCode(user.getPhone(),  "CHANGE_PASSWORD");
        if (!success) {
            throw new BusinessException(ErrorCode.ERROR, "验证码发送失败，请稍后重试");
        }
    }

    // 新增方法：发送修改手机号验证码
    @Override
    public void sendChangePhoneCode(String phone) {
        log.info("[发送修改手机号验证码] 手机号: {}", phone);

        if (!PHONE_PATTERN.matcher(phone).matches()) {
            throw new BusinessException(ErrorCode.ERROR, "手机号格式不正确");
        }

       // boolean success = weChatSmsService.sendVerifyCode(phone, "CHANGE_PHONE");
        boolean success = smsService.sendVerifyCode(phone,  "CHANGE_PHONE");
        if (!success) {
            throw new BusinessException(ErrorCode.ERROR, "验证码发送失败，请稍后重试");
        }
    }

    @Override
    public void sendBindPhoneCode(String phone) {
        log.info("[发送绑定手机号验证码] 手机号: {}", phone);

        if (!PHONE_PATTERN.matcher(phone).matches()) {
            throw new BusinessException(ErrorCode.ERROR, "手机号格式不正确");
        }

        boolean success = smsService.sendVerifyCode(phone, "BIND_PHONE");
        if (!success) {
            throw new BusinessException(ErrorCode.ERROR, "验证码发送失败，请稍后重试");
        }
    }

    // 新增方法：发送修改手机号验证码（发送到老手机号）
    @Override
    public void sendChangePhoneCodeByOldPhone(Long userId) {
        log.info("[发送修改手机号验证码（老手机号）] 用户 ID: {}", userId);

        User user = this.getById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        if (user.getPhone() == null || user.getPhone().isEmpty()) {
            throw new BusinessException(ErrorCode.ERROR, "请先绑定手机号");
        }

        boolean success = smsService.sendVerifyCode(user.getPhone(), "CHANGE_PHONE");
        if (!success) {
            throw new BusinessException(ErrorCode.ERROR, "验证码发送失败，请稍后重试");
        }

        log.info("[发送修改手机号验证码（老手机号）] 验证码已发送到手机号：{}", user.getPhone());
    }

    // 验证手机号验证码
    @Override
    public boolean verifyPhoneCode(String phone, String code) {
        log.info("[验证手机号验证码] 手机号：{}, 验证码：{}", phone, code);
        
        if (!PHONE_PATTERN.matcher(phone).matches()) {
            throw new BusinessException(ErrorCode.ERROR, "手机号格式不正确");
        }
        
        boolean isValid = smsService.verifyCode(phone, code, "CHANGE_PHONE");
        if (!isValid) {
            log.warn("[验证手机号验证码] 验证码错误或已过期，手机号：{}, 验证码：{}", phone, code);
            return false;
        }
        
        log.info("[验证手机号验证码] 验证成功，手机号：{}", phone);
        return true;
    }



    // 新增方法：发送修改用户名验证码
    @Override
    public void sendChangeUsernameCode(Long userId) {
        log.info("[发送修改用户名验证码] 用户ID: {}", userId);

        User user = this.getById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        if (user.getPhone() == null || user.getPhone().isEmpty()) {
            throw new BusinessException(ErrorCode.ERROR, "请先绑定手机号");
        }

        boolean success = smsService.sendVerifyCode(user.getPhone(), "CHANGE_USERNAME");
        if (!success) {
            throw new BusinessException(ErrorCode.ERROR, "验证码发送失败，请稍后重试");
        }

        log.info("[发送修改用户名验证码] 验证码已发送到手机号：{}", user.getPhone());
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean bindPhone(Long userId, String phone, String code) {
        log.info("[绑定手机号] 开始绑定，用户ID: {}, 手机号: {}", userId, phone);

        // 1. 验证手机号格式
        if (!PHONE_PATTERN.matcher(phone).matches()) {
            throw new BusinessException(ErrorCode.ERROR, "手机号格式不正确");
        }

        // 2. 获取用户信息
        User user = this.getById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        // 3. 检查是否已绑定手机号（已绑定应走修改流程）
        if (user.getPhone() != null && !user.getPhone().isEmpty()) {
            throw new BusinessException(ErrorCode.ERROR, "已绑定手机号，请使用修改手机号功能");
        }

        // 4. 验证验证码
        boolean codeValid = smsService.verifyCode(phone, code, "BIND_PHONE");
        if (!codeValid) {
            throw new BusinessException(ErrorCode.ERROR, "验证码错误或已过期");
        }

        // 5. 检查手机号是否已被其他用户使用
        User existingUser = findByPhone(phone);
        if (existingUser != null && !existingUser.getId().equals(userId)) {
            throw new BusinessException(ErrorCode.ERROR, "该手机号已被其他用户使用");
        }

        // 6. 绑定手机号
        user.setPhone(phone);
        boolean result = this.updateById(user);

        if (result) {
            log.info("[绑定手机号] 绑定成功，用户ID: {}, 手机号: {}", userId, phone);
        } else {
            log.error("[绑定手机号] 绑定失败，用户ID: {}", userId);
        }

        return result;
    }

    @Override
    public PriceMarkupRuleDTO getPriceMarkupRule(Long userId) {
        User user = this.getById(userId);
        if (user == null) {
            log.warn("[获取加价规则] 用户不存在，用户ID: {}", userId);
            // 返回默认规则
            return createDefaultRule();
        }

        PriceMarkupRuleDTO rule = new PriceMarkupRuleDTO();
        rule.setPriceMarkupType(user.getPriceMarkupType() != null ? user.getPriceMarkupType() : "fixed");
        rule.setPriceMarkupFixed(user.getPriceMarkupFixed() != null ? user.getPriceMarkupFixed() : BigDecimal.ZERO);
        rule.setPriceMarkupRatio(user.getPriceMarkupRatio() != null ? user.getPriceMarkupRatio() : BigDecimal.ZERO);

        return rule;
    }

    @Override
    public boolean updatePriceMarkupRule(Long userId, PriceMarkupRuleDTO rule) {
        log.info("[更新加价规则] 用户ID: {}, 规则: {}", userId, rule);

        // 验证规则参数
        if (rule == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "加价规则不能为空");
        }

        // 验证加价类型
        if (!"fixed".equals(rule.getPriceMarkupType()) && !"ratio".equals(rule.getPriceMarkupType())) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "加价类型必须是 fixed 或 ratio");
        }

        // 验证加价数值
        if ("fixed".equals(rule.getPriceMarkupType())) {
            if (rule.getPriceMarkupFixed() == null || rule.getPriceMarkupFixed().compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "固定加价金额必须大于等于0");
            }
            // 固定加价时，将比例加价设为 null 或 0
            if (rule.getPriceMarkupRatio() != null && rule.getPriceMarkupRatio().compareTo(BigDecimal.ZERO) != 0) {
                log.warn("[更新加价规则] 固定加价模式下，比例加价值将被重置为0");
            }
        } else if ("ratio".equals(rule.getPriceMarkupType())) {
            if (rule.getPriceMarkupRatio() == null || rule.getPriceMarkupRatio().compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "加价比例必须大于等于0");
            }
            // 比例加价时，将固定加价设为 null 或 0
            if (rule.getPriceMarkupFixed() != null && rule.getPriceMarkupFixed().compareTo(BigDecimal.ZERO) != 0) {
                log.warn("[更新加价规则] 比例加价模式下，固定加价值将被重置为0");
            }
        }

        // 获取用户
        User user = this.getById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        // 更新加价规则，根据类型清理不需要的字段
        user.setPriceMarkupType(rule.getPriceMarkupType());

        if ("fixed".equals(rule.getPriceMarkupType())) {
            user.setPriceMarkupFixed(rule.getPriceMarkupFixed());
            user.setPriceMarkupRatio(BigDecimal.ZERO);  // 或设为 null
        } else {
            user.setPriceMarkupRatio(rule.getPriceMarkupRatio());
            user.setPriceMarkupFixed(BigDecimal.ZERO);  // 或设为 null
        }

        boolean result = this.updateById(user);

        if (result) {
            log.info("[更新加价规则] 成功，用户ID: {}, 类型: {}, 值: {}",
                    userId,
                    rule.getPriceMarkupType(),
                    "fixed".equals(rule.getPriceMarkupType()) ? rule.getPriceMarkupFixed() : rule.getPriceMarkupRatio());
        } else {
            log.error("[更新加价规则] 失败，用户ID: {}", userId);
        }

        return result;
    }

    private PriceMarkupRuleDTO createDefaultRule() {
        PriceMarkupRuleDTO rule = new PriceMarkupRuleDTO();
        rule.setPriceMarkupType("fixed");
        rule.setPriceMarkupFixed(BigDecimal.ZERO);
        rule.setPriceMarkupRatio(BigDecimal.ZERO);
        return rule;

    }

    @Override
    public void bindWechatByCode(Long userId, String code) {
        // 1. 获取微信标识
        Map<String, Object> wxResult = weChatService.getOpenIdByCode(code);
        if (wxResult == null || !wxResult.containsKey("openid")) {
            String errmsg = wxResult != null ? (String) wxResult.get("errmsg") : "未知错误";
            throw new BusinessException(ErrorCode.BAD_REQUEST, "获取微信openid失败: " + errmsg);
        }
        String openid = (String) wxResult.get("openid");
        String unionid = (String) wxResult.get("unionid");

        // 2. 检查该微信是否已被其他账号绑定
        User conflictUser = null;
        
        // 优先检查 unionid 冲突
        if (StrUtil.isNotBlank(unionid)) {
            conflictUser = userMapper.selectByUnionid(unionid);
        }
        
        // 再检查 openid 冲突
        if (conflictUser == null) {
            conflictUser = userMapper.selectByOpenid(openid);
        }

        if (conflictUser != null && !conflictUser.getId().equals(userId)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "该微信已绑定其他账号");
        }

        // 3. 更新当前用户的微信关联信息
        User user = new User();
        user.setId(userId);
        user.setOpenid(openid);
        if (StrUtil.isNotBlank(unionid)) {
            user.setUnionid(unionid);
        }
        user.setUpdateTime(LocalDateTime.now());
        
        userMapper.updateById(user);
        userInfoCacheService.evict(userId);
        log.info("用户绑定微信成功: userId={}, openid={}, unionid={}", userId, openid, unionid);
    }

    /**
     * 更新用户后同步清理 Redis 用户信息缓存，保证产品列表展示的用户数据实时一致。
     * 覆盖所有走 userService.updateById 的入口（编辑资料/改密码/换绑手机号/设相册密码/加价规则等）。
     */
    @Override
    public boolean updateById(User entity) {
        boolean updated = super.updateById(entity);
        if (updated && entity != null && entity.getId() != null) {
            userInfoCacheService.evict(entity.getId());
        }
        return updated;
    }
}
