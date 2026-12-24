package com.example.ht.newdata.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.entity.AuthLoginReqVO;
import com.example.ht.entity.AuthLoginRespVO;
import com.example.ht.entity.CaptchaVO;
import com.example.ht.newdata.entity.Administrator;
import com.example.ht.common.PageResult;

import javax.validation.Valid;

/**
 * 用户信息表Service接口
 */
public interface AdministratorService extends IService<Administrator> {

    /**
     * 账号登录
     *
     * @param reqVO 登录信息
     * @return 登录结果
     */
    AuthLoginRespVO login(@Valid AuthLoginReqVO reqVO);
    /**
     * 生成验证码
     */
    CaptchaVO generateCaptcha();

    /**
     * 验证验证码
     */
    boolean verifyCaptcha(String uuid, String code);
    
    /**
     * 分页查询用户列表
     * 
     * @param page 页码
     * @param pageSize 每页数量
     * @param status 状态（可选）
     * @return 用户列表
     */
    PageResult<Administrator> getUserList(Integer page, Integer pageSize, Integer status);

    /**
     * 分页查询用户列表（带关键字搜索，管理端搜索框用）。
     *
     * @param page     页码
     * @param pageSize 每页数量
     * @param status   状态（可选）
     * @param keyword  关键字（可选）：按 用户名 / 真实姓名 / 手机号 模糊匹配；
     *                 为空时行为与本接口的 3 参数重载完全一致
     * @return 用户列表
     */
    PageResult<Administrator> getUserList(Integer page, Integer pageSize, Integer status, String keyword);
    
    /**
     * 根据用户名查询用户
     * 
     * @param username 用户名
     * @return 用户
     */
    Administrator getByUsername(String username);
    
    /**
     * 根据手机号查询用户
     * 
     * @param phone 手机号
     * @return 用户
     */
    Administrator getByPhone(String phone);
    
    /**
     * 添加用户
     * 
     * @param adminUser 用户
     * @return 是否成功
     */
    boolean addUser(Administrator adminUser);
    
    /**
     * 更新用户
     * 
     * @param adminUser 用户
     * @return 是否成功
     */
    boolean updateUser(Administrator adminUser);
    
    /**
     * 删除用户
     * 
     * @param id 用户ID
     * @return 是否成功
     */
    boolean deleteUser(Integer id);
    
    /**
     * 更新用户状态
     * 
     * @param id 用户ID
     * @param status 状态（0=正常，1=禁用——见 Administrator.status 注释）
     * @return 是否成功
     */
    boolean updateUserStatus(Integer id, Integer status);
    /**
     * 重置密码
     *
     * @param adminUser 用户
     * @return 是否成功
     */
    boolean resetPassword(Administrator adminUser);
    /**
     * 验证密码是否正确
     *
     */
    String validatePassword(String id,String password);

    /**
     * 向管理员绑定手机号发送"重置密码"短信验证码（需求 4）。
     *
     * <p>复用现有短信服务（SmsService，验证码类型沿用 {@code CHANGE_PASSWORD} 模板），
     * 不做新的短信通道。手机号取 admin_user.phone，未绑定手机号时直接报错。</p>
     *
     * @param adminId      目标管理员ID
     * @param passwordType {@code LOGIN} 登录密码 / {@code OPERATION} 操作密码
     * @return 是否发送成功
     */
    boolean sendPasswordResetCode(Integer adminId, String passwordType);

    /**
     * 用短信验证码重置管理员的登录密码或操作密码（需求 4）。
     *
     * <p>短信码校验通过后：按类型写入 password / operation_password（BCrypt），
     * 并让该账号其它在线会话失效（改密后旧会话必须重新登录）。</p>
     *
     * @param adminId      目标管理员ID
     * @param passwordType {@code LOGIN} / {@code OPERATION}
     * @param smsCode      短信验证码
     * @param newPassword  新密码（6~64 位）
     * @param currentToken 调用方当前 token（用于"本人重置"时保留自己的会话；可为空）
     * @return 是否重置成功
     */
    boolean resetPasswordBySms(Integer adminId, String passwordType, String smsCode,
                               String newPassword, String currentToken);
}