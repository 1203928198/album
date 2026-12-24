package com.example.ht.newdata.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.entity.AuthLoginReqVO;
import com.example.ht.entity.AuthLoginRespVO;
import com.example.ht.entity.CaptchaVO;
import com.example.ht.exception.BusinessException;
import com.example.ht.newdata.entity.Administrator;
import com.example.ht.newdata.mapper.AdministratorMapper;
import com.example.ht.newdata.service.AdministratorService;
import com.example.ht.common.PageResult;
import com.example.ht.user.entity.User;
import com.example.ht.util.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;

/**
 * 用户信息表Service实现类
 */
@Slf4j
@Service
public class AdministratorServiceImpl extends ServiceImpl<AdministratorMapper, Administrator> implements AdministratorService {

    private final PasswordEncoder passwordEncoder;
    public AdministratorServiceImpl(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    @Autowired
    private RedisTemplate redisTemplate;


    // 用于存储验证码，实际项目中可以使用Redis
    private final Map<String, String> captchaCache = new HashMap<>();


    @Autowired
    private JwtUtil jwtUtil;

    /** 短信服务：重置登录密码/操作密码时复用（需求 4）。 */
    @Autowired
    private com.example.ht.sms.service.SmsService smsService;

    /** 在线会话：改密后让旧会话失效。 */
    @Autowired
    private com.example.ht.security.AdminOnlineSessionService adminOnlineSessionService;

    /** 密码类型：登录密码。 */
    public static final String PASSWORD_TYPE_LOGIN = "LOGIN";

    /** 密码类型：操作密码（操作码）。 */
    public static final String PASSWORD_TYPE_OPERATION = "OPERATION";

    /**
     * 短信验证码类型。沿用短信配置里已有的"修改密码"模板（sms_template_code_pwd），
     * 不新增模板，避免上线后因为模板未配置而发不出短信。
     */
    private static final String SMS_CODE_TYPE = "CHANGE_PASSWORD";

    /** 密码长度口径：与新增/编辑管理员表单保持一致。 */
    private static final int PASSWORD_MIN_LENGTH = 6;
    private static final int PASSWORD_MAX_LENGTH = 64;

    /**
     * 账号登录
     *
     * @param reqVO 登录信息
     * @return 登录结果
     */
    @Override
    public AuthLoginRespVO login(AuthLoginReqVO reqVO) {

        // 1. 验证请求参数
        if (reqVO == null || reqVO.getUsername() == null || reqVO.getPassword() == null) {
            throw new IllegalArgumentException("用户名或密码不能为空");
        }
        if (reqVO.getCode() == null || reqVO.getUuid() == null) {
            throw new IllegalArgumentException("验证码数据为空");
        }
        // 加密密码
//        reqVO.setPassword(passwordEncoder.encode(reqVO.getPassword()));
        // 2. 根据用户名查找用户
        Administrator user = getByUsername(reqVO.getUsername());
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }


        // 3. 验证密码
        if (!passwordEncoder.matches(reqVO.getPassword(), user.getPassword())) {
            throw new IllegalArgumentException("密码错误");
        }

        // 4. 检查用户状态
        if (user.getStatus() != 0) {
            throw new IllegalArgumentException("用户账号异常，请联系管理员");
        }

        // 5. 生成JWT令牌
        //    管理端登录时长可配置：system_config.admin_login_expire_ms（毫秒，0/-1=永久）
        //    → yml jwt.admin-expiration → 代码默认值（永久），解析逻辑统一在 JwtUtil 内。
        //    注意：改配置只对新签发的 token 生效，已在用的 token 不受影响。
        // 注意：这里使用用户ID作为openid参数，因为当前登录流程没有提供openid
        String token = jwtUtil.generateAdminToken(String.valueOf(user.getId()), String.valueOf(user.getId()));

        // 6. 构建响应对象
        AuthLoginRespVO respVO = new AuthLoginRespVO();
        respVO.setId(user.getId());
        respVO.setUserName(user.getUserName());
        respVO.setRealName(user.getRealName());
        respVO.setGender(user.getGender());
        respVO.setPhone(user.getPhone());
        respVO.setEmail(user.getEmail());
        respVO.setCreateTime(user.getCreateTime());
        respVO.setUpdateTime(user.getUpdateTime());
        respVO.setStatus(user.getStatus());
        respVO.setAvatar(user.getAvatar());

        // 7. 将token设置到响应对象中（通过反射或者扩展AuthLoginRespVO类）
        try {
            respVO.getClass().getDeclaredField("token").setAccessible(true);
//            respVO.getClass().getDeclaredField("token").set(respVO, token);
            respVO.setToken(token);
        } catch (Exception e) {
            // 如果AuthLoginRespVO没有token字段，则忽略
            log.warn("AuthLoginRespVO没有token字段，无法设置令牌");
        }

        // 8. 补 token 过期时间戳（毫秒，epoch），供管理端展示「管理端登录时长（当前生效）」。
        //    直接取刚签发 token 的 exp，保证与 JWT 自身一致；任何异常都只记日志，不影响登录成功。
        try {
            Long expireAt = jwtUtil.getTokenExpireAt(token);
            if (expireAt != null) {
                respVO.setExpireAt(expireAt);
            }
        } catch (Exception e) {
            log.warn("回填登录过期时间(expireAt)失败，已忽略：{}", e.getMessage());
        }
        return respVO;
    }
    private String goalUid = "goal:Captcha";

    @Override
    public CaptchaVO generateCaptcha() {
        // 生成UUID作为验证码标识
        String uuid = UUID.randomUUID().toString();

        // 生成随机验证码
        String code = generateRandomCode(4);

        // 生成验证码图片
        String base64Image = generateCaptchaImage(code);

        // 存储验证码，设置过期时间（这里简单处理，实际项目建议用Redis）
//        captchaCache.put(uuid, code);
        redisTemplate.opsForValue().set(uuid, code, 60 * 5);
        // 可以启动一个定时任务删除过期的验证码

        return new CaptchaVO(uuid, base64Image);
    }

    @Override
    public boolean verifyCaptcha(String uuid, String code) {
        if (uuid == null || code == null) {
            return false;
        }

        String storedCode = captchaCache.get(uuid);
        if (storedCode == null) {
            return false;
        }

        // 验证成功后删除验证码，防止重复使用
        boolean result = storedCode.equalsIgnoreCase(code);
        if (result) {
            captchaCache.remove(uuid);
        }

        return result;
    }


    /**
     * 生成随机验证码
     */
    private String generateRandomCode(int length) {
        String chars = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
        Random random = new Random();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < length; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }

    /**
     * 生成验证码图片并转为Base64
     */
    private String generateCaptchaImage(String code) {
        int width = 120;
        int height = 40;

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics g = image.getGraphics();

        // 设置背景色
        g.setColor(new Color(240, 240, 240));
        g.fillRect(0, 0, width, height);

        // 绘制边框
        g.setColor(Color.GRAY);
        g.drawRect(0, 0, width - 1, height - 1);

        // 绘制干扰线
        Random random = new Random();
        for (int i = 0; i < 10; i++) {
            int x1 = random.nextInt(width);
            int y1 = random.nextInt(height);
            int x2 = random.nextInt(width);
            int y2 = random.nextInt(height);
            g.setColor(new Color(random.nextInt(256), random.nextInt(256), random.nextInt(256)));
            g.drawLine(x1, y1, x2, y2);
        }

        // 绘制验证码
        g.setFont(new Font("Arial", Font.BOLD, 24));
        for (int i = 0; i < code.length(); i++) {
            g.setColor(new Color(random.nextInt(100), random.nextInt(100), random.nextInt(100)));
            g.drawString(String.valueOf(code.charAt(i)), 20 + i * 20, 28);
        }

        g.dispose();

        // 转为Base64
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            ImageIO.write(image, "PNG", baos);
            byte[] imageBytes = baos.toByteArray();
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(imageBytes);
        } catch (IOException e) {
            throw new RuntimeException("生成验证码图片失败", e);
        }
    }

    @Override
    public PageResult<Administrator> getUserList(Integer page, Integer pageSize, Integer status) {
        return getUserList(page, pageSize, status, null);
    }

    /**
     * 分页查询管理员列表（带关键字模糊搜索）。
     *
     * <p>为什么要加 keyword：管理端「设置 - 管理员」页的搜索框一直存在并一直把 keyword 发到
     * {@code GET /administrator/list}，但该接口只声明了 page/pageSize/status，关键字被 Spring 静默忽略
     * —— 用户输入任何内容点搜索都等于"刷新当前页"，看起来像搜索坏了（2026-09-19 接口契约审计发现）。
     * 这里按 用户名 / 真实姓名 / 手机号 三个字段做 LIKE 匹配，keyword 为空时行为与改动前完全一致。</p>
     */
    @Override
    public PageResult<Administrator> getUserList(Integer page, Integer pageSize, Integer status, String keyword) {
        log.info("查询用户列表，页码：{}，每页数量：{}，状态：{}，关键字：{}", page, pageSize, status, keyword);

        LambdaQueryWrapper<Administrator> queryWrapper = new LambdaQueryWrapper<>();
        if (status != null) {
            queryWrapper.eq(Administrator::getStatus, status);
        }
        String trimmedKeyword = keyword == null ? null : keyword.trim();
        if (StringUtils.hasText(trimmedKeyword)) {
            // 三个字段任意命中即可（OR），且各字段内部再收窄 status 等既有条件（AND）
            queryWrapper.and(wrapper -> wrapper
                    .like(Administrator::getUserName, trimmedKeyword)
                    .or().like(Administrator::getRealName, trimmedKeyword)
                    .or().like(Administrator::getPhone, trimmedKeyword));
        }
        queryWrapper.orderByDesc(Administrator::getUpdateTime);

        IPage<Administrator> pageResult = this.page(new Page<>(page, pageSize), queryWrapper);

        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), pageResult.getSize(), pageResult.getCurrent());
    }

    @Override
    public Administrator getByUsername(String username) {
        log.info("根据用户名查询用户，用户名：{}", username);
        if (!StringUtils.hasText(username)) {
            return null;
        }
        return baseMapper.findByUsername(username);
    }

    @Override
    public Administrator getByPhone(String phone) {
        log.info("根据手机号查询用户，手机号：{}", phone);
        if (!StringUtils.hasText(phone)) {
            return null;
        }
        return baseMapper.findByPhone(phone);
    }

    /**
     * 新增后台管理员账号（子管理员）。
     *
     * <p><b>为什么把判重失败从「return false」改成抛 BusinessException</b>：
     * 原来三个不同的失败原因（账号重复 / 手机号重复 / save 失败）在 Controller 里会被统一
     * 渲染成同一句 {@code "添加失败，用户名可能已存在"}，甲方按字面理解就会以为是自己账号名撞了，
     * 反复换账号名也加不出来（2026-09-22 线上实测：账号 {@code ap-guangzhou} 在 admin_user 里并不存在，
     * 真正撞的是手机号 13369459890，日志里是 {@code 手机号已存在，手机号：13369459890}）。
     * 现在每个字段各自抛出「谁重复了、被谁占用」的明确文案，前端直接展示后端 message。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean addUser(Administrator adminUser) {
        log.info("添加用户，用户名：{}", adminUser.getUserName());

        // 操作码属于管理员敏感凭据：新增时必须提供，并与登录密码一样只保存 BCrypt 哈希。
        // Service 再校验一次，避免绕过 Controller 的内部调用写入空操作码。
        if (adminUser == null || !StringUtils.hasText(adminUser.getOperationCode())) {
            throw new BusinessException(400, "操作码不能为空");
        }
        String rawOperationCode = adminUser.getOperationCode().trim();
        if (rawOperationCode.length() < 6 || rawOperationCode.length() > 64) {
            throw new BusinessException(400, "操作码长度应为6到64个字符");
        }

        // 1) 账号（唯一登录名）判重——只按真正的用户名判重
        Administrator existingByUsername = baseMapper.findByUsername(adminUser.getUserName());
        if (existingByUsername != null) {
            log.warn("账号已存在，用户名：{}", adminUser.getUserName());
            throw new BusinessException(400,
                    "账号「" + adminUser.getUserName() + "」已存在，请更换账号名");
        }

        // 2) 手机号判重（既有业务规则：一个手机号只允许绑一个后台账号）
        if (StringUtils.hasText(adminUser.getPhone())) {
            Administrator existingByPhone = baseMapper.findByPhone(adminUser.getPhone());
            if (existingByPhone != null) {
                log.warn("手机号已存在，手机号：{}，占用账号：{}",
                        adminUser.getPhone(), existingByPhone.getUserName());
                throw new BusinessException(400,
                        "手机号「" + adminUser.getPhone() + "」已被账号「"
                                + existingByPhone.getUserName() + "」使用，请更换手机号后重试");
            }
        }

        // 3) 状态默认值：admin_user.status 的口径是 0=正常、1=禁用
        //    （登录校验 {@code user.getStatus() != 0} 抛"账号异常"、PermissionService.isAdministratorLoginEnabled
        //     也要求 status==0）。原实现默认写 1，等于"接口不传 status 时新建出来的管理员是禁用状态、
        //     无法登录"，这里按真实口径修正为 0。
        if (adminUser.getStatus() == null) {
            adminUser.setStatus(0);
        }
        //密码加密
        adminUser.setPassword(passwordEncoder.encode(adminUser.getPassword()));
        adminUser.setOperationCode(passwordEncoder.encode(rawOperationCode));
        return this.save(adminUser);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateUser(Administrator adminUser) {
        log.info("更新用户，ID：{}", adminUser.getId());

        // 编辑时允许修改登录账号，但必须保持非空、格式合法且全局唯一。
        if (!StringUtils.hasText(adminUser.getUserName())) {
            throw new BusinessException(400, "管理员账号不能为空");
        }
        String userName = adminUser.getUserName().trim();
        if (userName.length() < 3 || userName.length() > 20) {
            throw new BusinessException(400, "管理员账号长度应为3到20个字符");
        }
        adminUser.setUserName(userName);
        Administrator existingByUsername = baseMapper.findByUsername(userName);
        if (existingByUsername != null && !existingByUsername.getId().equals(adminUser.getId())) {
            log.warn("账号名已被其他管理员使用，用户名：{}，占用ID：{}",
                    userName, existingByUsername.getId());
            throw new BusinessException(400,
                    "账号「" + userName + "」已被其他管理员使用，请更换账号名");
        }

        // 验证手机号是否已被其他用户使用
        if (StringUtils.hasText(adminUser.getPhone())) {
            Administrator existingByPhone = baseMapper.findByPhone(adminUser.getPhone());
            if (existingByPhone != null && !existingByPhone.getId().equals(adminUser.getId())) {
                log.warn("手机号已被其他用户使用，手机号：{}，占用ID：{}",
                        adminUser.getPhone(), existingByPhone.getId());
                throw new BusinessException(400,
                        "手机号「" + adminUser.getPhone() + "」已被账号「"
                                + existingByPhone.getUserName() + "」使用，请更换手机号后重试");
            }
        }
        if (StrUtil.isNotBlank(adminUser.getPassword())) {
            adminUser.setPassword(passwordEncoder.encode(adminUser.getPassword()));
        } else {
            // 编辑资料未填写新密码时保持原密码，禁止把空字符串写进数据库。
            adminUser.setPassword(null);
        }
        if (StrUtil.isNotBlank(adminUser.getOperationCode())) {
            String operationCode = adminUser.getOperationCode().trim();
            if (operationCode.length() < 6 || operationCode.length() > 64) {
                throw new BusinessException(400, "操作码长度应为6到64个字符");
            }
            adminUser.setOperationCode(passwordEncoder.encode(operationCode));
        } else {
            // 留空表示不修改；操作码哈希永远不会回传前端。
            adminUser.setOperationCode(null);
        }
        return this.updateById(adminUser);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteUser(Integer id) {
        log.info("删除用户，ID：{}", id);
        return this.removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateUserStatus(Integer id, Integer status) {
        log.info("更新用户状态，ID：{}，状态：{}", id, status);
        Administrator adminUser = new Administrator();
        adminUser.setId(id);
        adminUser.setStatus(status);
        return this.updateById(adminUser);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean resetPassword(Administrator adminUser) {
        log.info("更新用户，ID：{}", adminUser.getId());
        Administrator administrator = baseMapper.selectById(adminUser.getId());
        if(administrator == null){
            return false;
        }
        // 【安全修正】原实现在 password 为空时会把密码悄悄重置成"账号名本身"
        // （passwordEncoder.encode(administrator.getUserName())），这是一个可被静默利用的弱口令后门：
        // 任何人调 PUT /administrator/reset 只传 id，就得到密码=账号名的可用账号。
        // 管理端「重置密码」弹窗本身强制输入新密码（adminRules.password min 6），因此改为明确报错不影响正常流程。
        if (StrUtil.isBlank(adminUser.getPassword())) {
            log.warn("重置密码被拒绝：新密码为空，ID：{}", adminUser.getId());
            throw new BusinessException(400, "新密码不能为空");
        }
        administrator.setPassword(passwordEncoder.encode(adminUser.getPassword()));
        return this.updateById(administrator);
    }
    /**
     * 发送"重置密码"短信验证码（需求 4）。
     *
     * <p>为什么要单独做这个流程：操作密码（操作码）是"保存类操作"的第二道门禁，
     * 管理员一旦忘记就会连"改自己密码"这种写接口都调不进去（写操作全部要求操作码），
     * 形成死锁。因此重置类接口改用"手机号 + 短信验证码"作为身份凭证，
     * 短信通道与验证码校验完全复用现有的 SmsService（不新开通道、不新增模板）。</p>
     */
    @Override
    public boolean sendPasswordResetCode(Integer adminId, String passwordType) {
        Administrator administrator = requireResetTarget(adminId, passwordType);
        String phone = administrator.getPhone();
        if (!StringUtils.hasText(phone)) {
            throw new BusinessException(400, "该管理员未绑定手机号，无法通过短信重置密码");
        }
        log.info("发送管理员密码重置验证码: adminId={}, type={}, phone={}",
                adminId, normalizePasswordType(passwordType), maskPhone(phone));
        boolean sent = smsService.sendVerifyCode(phone, SMS_CODE_TYPE);
        if (!sent) {
            throw new BusinessException(500, "验证码发送失败，请稍后重试");
        }
        return true;
    }

    /**
     * 用短信验证码重置登录密码 / 操作密码（需求 4）。
     *
     * <p>成功后：按类型写入 password 或 operation_password（BCrypt），并吊销该管理员的其它在线会话
     * ——改密后旧 token 必须失效，否则"改了密码但别人还登着"等于没改。
     * 调用方自己的会话会被保留（本人重置时不必立刻被踢回登录页）。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean resetPasswordBySms(Integer adminId, String passwordType, String smsCode,
                                      String newPassword, String currentToken) {
        Administrator administrator = requireResetTarget(adminId, passwordType);
        String type = normalizePasswordType(passwordType);

        if (!StringUtils.hasText(smsCode)) {
            throw new BusinessException(400, "短信验证码不能为空");
        }
        if (!StringUtils.hasText(newPassword)) {
            throw new BusinessException(400, "新密码不能为空");
        }
        String password = newPassword.trim();
        if (password.length() < PASSWORD_MIN_LENGTH || password.length() > PASSWORD_MAX_LENGTH) {
            throw new BusinessException(400, "新密码长度应为" + PASSWORD_MIN_LENGTH + "到"
                    + PASSWORD_MAX_LENGTH + "个字符");
        }
        if (!StringUtils.hasText(administrator.getPhone())) {
            throw new BusinessException(400, "该管理员未绑定手机号，无法通过短信重置密码");
        }
        if (!smsService.verifyCode(administrator.getPhone(), smsCode.trim(), SMS_CODE_TYPE)) {
            throw new BusinessException(400, "短信验证码错误或已过期");
        }

        Administrator update = new Administrator();
        update.setId(administrator.getId());
        if (PASSWORD_TYPE_OPERATION.equals(type)) {
            update.setOperationCode(passwordEncoder.encode(password));
        } else {
            update.setPassword(passwordEncoder.encode(password));
        }
        boolean success = this.updateById(update);
        if (!success) {
            throw new BusinessException(500, "密码重置失败，请稍后重试");
        }

        // 改密即失效旧会话：登录密码与操作密码都属于"凭证"，被重置后原持有者不应继续在线。
        int revoked = adminOnlineSessionService.revokeAllForAdmin(administrator.getId(), currentToken);
        log.info("管理员密码已通过短信重置: adminId={}, type={}, 吊销会话数={}", administrator.getId(), type, revoked);
        return true;
    }

    /**
     * 校验重置目标与密码类型（发送验证码 / 执行重置共用）。
     */
    private Administrator requireResetTarget(Integer adminId, String passwordType) {
        if (adminId == null) {
            throw new BusinessException(400, "管理员ID不能为空");
        }
        // 先校验类型：避免非法类型走到"发短信/改库"环节
        normalizePasswordType(passwordType);
        Administrator administrator = baseMapper.selectById(adminId);
        if (administrator == null) {
            throw new BusinessException(404, "管理员不存在");
        }
        return administrator;
    }

    private static String normalizePasswordType(String passwordType) {
        String type = passwordType == null ? "" : passwordType.trim().toUpperCase(Locale.ROOT);
        if (!PASSWORD_TYPE_LOGIN.equals(type) && !PASSWORD_TYPE_OPERATION.equals(type)) {
            throw new BusinessException(400, "密码类型只能是 LOGIN 或 OPERATION");
        }
        return type;
    }

    /** 日志里不打完整手机号。 */
    private static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) return "***";
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    @Override
    public String validatePassword(String id,String password) {
        Administrator administrator = baseMapper.selectById(Integer.parseInt(id));
        if (administrator == null) {
            return "此用户不存在！";
        }
        if (!passwordEncoder.matches(password, administrator.getPassword())) {
            return "此密码与当前账号密码不一致，请重新输入！";
        }
        return "true";
    }
}
