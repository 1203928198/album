package com.example.ht.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.user.dto.PriceMarkupRuleDTO;
import com.example.ht.user.entity.User;
import com.example.ht.exception.BusinessException;
import org.springframework.transaction.annotation.Transactional;

/**
 * 用户Service接口
 *
 * @author ht
 * @since 2024-01-01
 */
public interface UserService extends IService<User> {

    User findByUsername(String username);

    boolean register(User user);

    /**
     * 修改密码（带验证码验证）
     *
     * @param userId 用户ID
     * @param newPassword 新密码
     * @param code 验证码
     * @return 是否成功
     */
    boolean updatePassword(Long userId, String newPassword, String code);

    boolean verifyCurrentPassword(Long userId, String password);

    /**
     * 更换手机号（带验证码验证）
     *
     * @param userId 用户ID
     * @param newPhone 新手机号
     * @param code 验证码
     * @return 是否成功
     */
    boolean updatePhone(Long userId, String newPhone, String code);

    User findByPhone(String phone);

    boolean setAlbumPassword(Long userId, String password, Integer visibility);

    boolean verifyAlbumPassword(Long userId, String password);

    Integer getAlbumVisibility(Long userId);

    boolean updateAlbumVisibility(Long userId, Integer visibility);

    /**
     * 修改登录账号
     * @param userId 用户ID
     * @param newUsername 新账号
     * @param code 验证码
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    boolean updateUsername(Long userId, String newUsername, String code);

    /**
     * 检查用户名是否可用
     * @param username 用户名
     * @return 是否可用
     */
    boolean isUsernameAvailable(String username);

    /**
     * 发送修改密码验证码
     * @param userId 用户ID
     */
    void sendChangePasswordCode(Long userId) throws BusinessException;

    /**
     * 发送修改手机号验证码
     * @param phone 手机号
     */
    void sendChangePhoneCode(String phone) throws BusinessException;

    /**
     * 发送首次绑定手机号验证码
     * @param phone 手机号
     */
    void sendBindPhoneCode(String phone) throws BusinessException;

    /**
     * 发送修改手机号验证码（发送到老手机号，用于身份验证）
     * @param userId 用户 ID
     */
    void sendChangePhoneCodeByOldPhone(Long userId) throws BusinessException;

    /**
     * 验证手机号验证码（用于修改手机号时验证老手机号）
     * @param phone 手机号
     * @param code 验证码
     * @return 是否验证通过
     */
    boolean verifyPhoneCode(String phone, String code) throws BusinessException;

    /**
     * 发送修改用户名验证码
     * @param userId 用户ID
     */
    void sendChangeUsernameCode(Long userId) throws BusinessException;


    /**
     * 首次绑定手机号（无需旧手机验证）
     * @param userId 用户ID
     * @param phone 手机号
     * @param code 验证码
     * @return 是否成功
     */
    boolean bindPhone(Long userId, String phone, String code);

    /**
     * 获取用户的加价规则
     */
    PriceMarkupRuleDTO getPriceMarkupRule(Long userId);

    /**
     * 更新用户的加价规则
     */
    boolean updatePriceMarkupRule(Long userId, PriceMarkupRuleDTO  rule);

    /**
     * 通过微信login code绑定openid到指定用户
     * @param userId 用户ID
     * @param code 微信wx.login获取的code
     */
    void bindWechatByCode(Long userId, String code);
}
