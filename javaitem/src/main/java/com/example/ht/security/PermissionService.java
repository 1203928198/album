package com.example.ht.security;

import com.example.ht.dto.AdminUserDTO;
import com.example.ht.newdata.entity.Administrator;
import com.example.ht.newdata.service.AdministratorService;
import com.example.ht.service.AdminUserService;
import com.example.ht.user.entity.User;
import com.example.ht.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * 权限服务
 * 提供细粒度的权限控制
 * 
 * @author ht
 * @since 2025-09-04
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PermissionService {
    
    private final UserService userService;
    private final AdminUserService adminUserService;
    private final AdministratorService administratorService;
    
    // 管理员用户名列表（可配置化）
    private static final Set<String> ADMIN_USERNAMES = new HashSet<>(Arrays.asList(
        "admin", "root", "administrator"
    ));
    
    // 权限常量
    public static final String PERM_USER_MANAGE = "user:manage";
    public static final String PERM_PRODUCT_MANAGE = "product:manage";
    public static final String PERM_ORDER_MANAGE = "order:manage";
    public static final String PERM_PAYMENT_MANAGE = "payment:manage";
    public static final String PERM_SYSTEM_CONFIG = "system:config";
    public static final String PERM_DATA_EXPORT = "data:export";
    /**
     * 平台经营数据统计查看（后台 Dashboard / 热销商品 / 成交用户等统计接口）。
     *
     * <p>背景：这些接口会返回全平台销售额、利润、提现金额，`/deal-users` 还带买家手机号，
     * 而原先这些方法调用的是 {@code checkAdminPermission(String)} 一参重载——它只判断
     * "当前登录者是启用的后台管理员"，不判权限位，等于任何子管理员都能读全平台经营数据与买家 PII。
     * 新增本权限码后改用两参重载：未显式配置权限的管理员仍默认全通（兼容旧账号），
     * 一旦管理员被显式配置了权限集合，就必须勾选本项才能看统计。</p>
     */
    public static final String PERM_STATISTICS_VIEW = "statistics:view";
    public static final String PERM_ADMIN_MANAGE = "admin:manage";

    // 管理后台细粒度菜单权限。旧的八个粗权限常量继续保留，用于兼容历史分配记录。
    public static final String PERM_DASHBOARD_OVERVIEW = "dashboard:overview";
    public static final String PERM_DASHBOARD_HOT_PRODUCTS = "dashboard:hot-products";
    public static final String PERM_DASHBOARD_DEAL_USERS = "dashboard:deal-users";
    public static final String PERM_USER_LIST = "user:list";
    public static final String PERM_MERCHANT_MANAGE = "merchant:manage";
    public static final String PERM_AGENT_MANAGE = "agent:manage";
    public static final String PERM_MERCHANT_ONBOARD = "merchant:onboard";
    public static final String PERM_PRODUCT_CATALOG = "product:catalog";
    public static final String PERM_ORDER_LIST = "order:list";
    public static final String PERM_ORDER_REFUND = "order:refund";
    public static final String PERM_ORDER_INTERVENTION = "order:intervention";
    public static final String PERM_FINANCE_TRANSACTIONS = "finance:transactions";
    public static final String PERM_FINANCE_SELF_INCOME = "finance:self-income";
    public static final String PERM_FINANCE_COMMISSION = "finance:commission";
    public static final String PERM_FINANCE_COMMISSION_WITHDRAWAL = "finance:commission-withdrawal";
    public static final String PERM_FINANCE_WITHDRAW_INSTRUCTIONS = "finance:withdraw-instructions";
    public static final String PERM_FINANCE_STATEMENT = "finance:statement";
    public static final String PERM_FINANCE_PAYMENT_INFO = "finance:payment-info";
    public static final String PERM_NOTICE_MANAGE = "notice:manage";
    public static final String PERM_MESSAGE_CHAT = "message:chat";
    public static final String PERM_MESSAGE_RECORDS = "message:records";
    public static final String PERM_MESSAGE_NOTIFICATION = "message:notification";
    public static final String PERM_ADMIN_ACCOUNTS = "admin:accounts";
    public static final String PERM_ADMIN_ONLINE = "admin:online";
    public static final String PERM_ADMIN_LOGIN_HISTORY = "admin:login-history";
    public static final String PERM_IMAGE_SEARCH_SERVICE = "image-search:service";
    public static final String PERM_IMAGE_SEARCH_STATS = "image-search:stats";
    public static final String PERM_IMAGE_SEARCH_WORKERS = "image-search:workers";
    public static final String PERM_IMAGE_SEARCH_CONFIG = "image-search:config";
    public static final String PERM_SYNC_RULES = "sync:rules";
    public static final String PERM_SYNC_TASKS = "sync:tasks";
    public static final String PERM_MOVE_CONFIG = "move:config";
    public static final String PERM_ES_COLLECT = "es:collect";
    public static final String PERM_ES_STATS = "es:stats";
    public static final String PERM_ES_FALLBACK = "es:fallback";
    public static final String PERM_OCR_STATS = "ocr:stats";
    public static final String PERM_TRANSFER_OCR_STATS = "ocr:transfer-stats";
    public static final String PERM_THIRD_PARTY_CONFIG = "third-party:config";
    public static final String PERM_SYSTEM_SETTINGS = "system:settings";
    public static final String PERM_OPERATION_LOG = "system:operation-log";

    // ==================== 菜单级权限（补齐"全部子菜单可分配"） ====================
    // 背景：上面这批权限码是"接口簇"级，与侧边栏菜单不是一一对应——
    // 例如 system:settings 一个码同时覆盖「系统设置」和「三方配置」下 14 个页面，
    // move:config 一个码覆盖「一键搬家/抓取源/自动搬家/商品抓取」4 个页面，
    // 结果管理员在分配界面只能整簇勾选，无法只给某一个子菜单，也无法做到
    // 「未分配的子菜单隐藏」。下面按侧边栏真实菜单补细分码，旧码继续保留兼容。

    /** 订单投诉（原与退款共用 order:refund）。 */
    public static final String PERM_ORDER_COMPLAINT = "order:complaint";
    /** 评价管理（原挂在 product:catalog 下）。 */
    public static final String PERM_ORDER_REVIEW = "order:review";

    /** 一键搬家配置（move:config 细分）。 */
    public static final String PERM_MOVE_ONE_CLICK = "move:one-click";
    /** 搬家抓取源配置（move:config 细分）。 */
    public static final String PERM_MOVE_FETCH_CONFIG = "move:fetch-config";
    /** 自动搬家扫描配置（move:config 细分）。 */
    public static final String PERM_MOVE_AUTO_SCAN = "move:auto-scan";
    /** 商品抓取配置（move:config 细分）。 */
    public static final String PERM_MOVE_API_TOKEN = "move:api-token";

    /** 三方配置 - 短信配置。 */
    public static final String PERM_CONFIG_SMS = "config:sms";
    /** 三方配置 - 云储配置。 */
    public static final String PERM_CONFIG_CLOUD_STORAGE = "config:cloud-storage";
    /** 三方配置 - 微信识别。 */
    public static final String PERM_CONFIG_WECHAT_IDENTIFY = "config:wechat-identify";
    /** 三方配置 - 微信配置。 */
    public static final String PERM_CONFIG_WECHAT = "config:wechat";
    /** 三方配置 - 搬家通知配置。 */
    public static final String PERM_CONFIG_MOVE_NOTIFICATION = "config:move-notification";
    /** 三方配置 - 小程序授权。 */
    public static final String PERM_CONFIG_MINIAPP_AUTH = "config:miniapp-auth";
    /** 三方配置 - 客户端下载。 */
    public static final String PERM_CONFIG_MARKETING_DOWNLOAD = "config:marketing-download";
    /** 三方配置 - 公众号关注。 */
    public static final String PERM_CONFIG_MARKETING_FOLLOW = "config:marketing-follow";
    /** 三方配置 - 分享配置。 */
    public static final String PERM_CONFIG_MARKETING_SHARE = "config:marketing-share";
    /** 三方配置 - 客服配置（联系方式 + 客服跳转链接）。 */
    public static final String PERM_CONFIG_CUSTOMER_SERVICE = "config:customer-service";
    /** 三方配置 - 自定义域名。 */
    public static final String PERM_CONFIG_DOMAIN = "config:domain";
    /** 三方配置 - 域名管理。 */
    public static final String PERM_CONFIG_PLATFORM_DOMAIN = "config:platform-domain";
    /** 三方配置 - 店铺人气配置。 */
    public static final String PERM_CONFIG_SHOP_POPULARITY = "config:shop-popularity";
    /** 三方配置 - 店铺列表分页配置。 */
    public static final String PERM_CONFIG_SHOP_LIST_PAGE_SIZE = "config:shop-list-page-size";
    /** H5 平台链接（顶层菜单，接口与三方配置共用 system-config）。 */
    public static final String PERM_CONFIG_SHOP_LINK_DEFAULT = "config:shop-link-default";

    /**
     * 超管账号名（admin_user.user_name）：拥有全部权限、不受子管理员权限约束，
     * 且只有超管可维护子管理员的权限集合。
     * 与 {@link #ADMIN_USERNAMES} 及 WxAuthServiceImpl 的账号名单保持一致。
     */
    public static final Set<String> SUPER_ADMIN_USERNAMES = new HashSet<>(Arrays.asList(
            "admin", "root", "administrator"
    ));

    /**
     * 追加的超管账号名（配置项 admin.super-usernames，逗号分隔；环境变量 ADMIN_SUPER_USERNAMES）。
     *
     * <p>为什么需要它：某些环境的后台管理员用户名既不是 admin 也不是 root，
     * 例如生产库当前唯一的后台账号是 {@code q63571037}。此时维护子管理员权限的接口
     * （{@code PUT /administrator/permissions}）会被超管校验挡成 403 ——
     * 「能看能读、保存不通」，权限分配功能形同不可用。
     * 与其改判定逻辑或再建一个 admin 账号，不如把"谁能分配权限"做成可配置。</p>
     *
     * <p>默认名单（admin/root/administrator）恒定有效，本配置只是**追加**，不会削弱默认行为。
     * 用静态字段是因为 {@link #isSuperAdminUserName(String)} 是静态方法、
     * 被 AdminPermissionServiceImpl 等直接委托调用；Spring 通过下面的 setter 注入一次。</p>
     */
    private static volatile Set<String> extraSuperAdminUserNames = Collections.emptySet();

    /** 由 Spring 注入 admin.super-usernames（默认空）。用 setter 注入以便解析逗号分隔值。 */
    @Value("${admin.super-usernames:}")
    public void setExtraSuperAdminUserNames(String value) {
        Set<String> parsed = new HashSet<>();
        if (value != null) {
            for (String part : value.split(",")) {
                String name = part == null ? "" : part.trim().toLowerCase();
                if (!name.isEmpty()) {
                    parsed.add(name);
                }
            }
        }
        extraSuperAdminUserNames = Collections.unmodifiableSet(parsed);
        if (!parsed.isEmpty()) {
            log.info("超管名单已扩展: 默认={} 追加配置={}", SUPER_ADMIN_USERNAMES, parsed);
        }
    }

    public static boolean isSuperAdminUserName(String userName) {
        if (userName == null) {
            return false;
        }
        String name = userName.trim().toLowerCase();
        return SUPER_ADMIN_USERNAMES.contains(name) || extraSuperAdminUserNames.contains(name);
    }
    
    public boolean isAdmin(Long userId) {
        if (userId == null || !SecurityUserUtil.isBackofficeAdministrator()) {
            return false;
        }

        return isEnabledAdministrator(userId);
    }

    private boolean isEnabledAdministrator(Long userId) {
        try {
            Administrator administrator = administratorService.getById(userId);
            return isAdministratorLoginEnabled(administrator);
        } catch (Exception e) {
            log.error("检查管理员权限失败: userId={}", userId, e);
            return false;
        }
    }

    /**
     * 判断当前认证是否代表一个仍处于启用状态的后台管理员。
     *
     * <p>管理员路径的访问控制不能只依赖 JWT 中的 tokenType 声明：管理员被禁用后，
     * 之前签发的 token 仍可能在有效期内。因此这里同时校验认证身份、管理员角色以及
     * admin_user 表中的实时账号状态，供 Spring Security 的路径授权表达式调用。</p>
     */
    public boolean isAdmin(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || !hasBackofficeAdminAuthority(authentication)) {
            return false;
        }

        Long userId = parseUserId(authentication.getPrincipal());
        if (userId == null) {
            return false;
        }

        return isEnabledAdministrator(userId);
    }

    private boolean hasBackofficeAdminAuthority(Authentication authentication) {
        if (authentication.getAuthorities() == null) {
            return false;
        }
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if (authority != null
                    && SecurityUserUtil.ROLE_BACKOFFICE_ADMIN.equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private Long parseUserId(Object principal) {
        if (principal == null) {
            return null;
        }
        try {
            return Long.valueOf(String.valueOf(principal));
        } catch (NumberFormatException e) {
            log.warn("管理员认证主体不是有效用户ID: {}", principal);
            return null;
        }
    }

    private boolean isAdministratorLoginEnabled(Administrator administrator) {
        return administrator != null && Integer.valueOf(0).equals(administrator.getStatus());
    }
    
    /**
     * 检查用户是否为管理员
     */
    public boolean isAdmin(User user) {
        if (user == null) {
            return false;
        }
        
        // 检查用户状态
        if (user.getStatus() != 1) {
            return false;
        }
        
        // 检查用户名
        return ADMIN_USERNAMES.contains(user.getUsername().toLowerCase());
    }
    public boolean isAdminUser(AdminUserDTO userDetail) {
        if (userDetail == null) {
            return false;
        }

        // 检查用户状态
        if (userDetail.getStatus() != 1) {
            return false;
        }

        // 检查用户名
        return ADMIN_USERNAMES.contains(userDetail.getUsername().toLowerCase());
    }
    
    /**
     * 检查用户是否有指定权限
     */
    public boolean hasPermission(Long userId, String permission) {
        if (userId == null || permission == null) {
            return false;
        }
        
        try {
            User user = userService.getById(userId);
            if (user == null || user.getStatus() != 1) {
                return false;
            }
            
            // 管理员拥有所有权限
            if (isAdmin(user)) {
                return true;
            }
            
            // 根据权限类型进行具体检查
            return checkSpecificPermission(user, permission);
            
        } catch (Exception e) {
            log.error("权限检查失败: userId={}, permission={}", userId, permission, e);
            return false;
        }
    }
    
    /**
     * 检查特定权限
     */
    private boolean checkSpecificPermission(User user, String permission) {
        switch (permission) {
            case PERM_USER_MANAGE:
            case PERM_SYSTEM_CONFIG:
            case PERM_DATA_EXPORT:
                // 这些权限只有管理员才有
                return false;
                
            case PERM_PRODUCT_MANAGE:
                // 商品管理：管理员或VIP用户
                return user.getIsVip() == 1;
                
            case PERM_ORDER_MANAGE:
                // 订单管理：所有用户都可以管理自己的订单
                return true;
                
            case PERM_PAYMENT_MANAGE:
                // 支付管理：所有用户都可以进行支付操作
                return true;
                
            default:
                log.warn("未知权限: {}", permission);
                return false;
        }
    }
    
    /**
     * 要求管理员权限
     */
    public void requireAdmin(Long userId) {
        if (!isAdmin(userId)) {
            throw new SecurityException("需要管理员权限");
        }
    }
    
    /**
     * 要求指定权限
     */
    public void requirePermission(Long userId, String permission) {
        if (!hasPermission(userId, permission)) {
            throw new SecurityException("权限不足: " + permission);
        }
    }
    
    /**
     * 检查资源所有权
     */
    public boolean isResourceOwner(Long userId, Long resourceOwnerId) {
        if (userId == null || resourceOwnerId == null) {
            return false;
        }
        
        // 管理员可以访问所有资源
        if (isAdmin(userId)) {
            return true;
        }
        
        // 检查是否为资源所有者
        return userId.equals(resourceOwnerId);
    }
    
    /**
     * 要求资源所有权
     */
    public void requireResourceOwnership(Long userId, Long resourceOwnerId, String resourceType) {
        if (!isResourceOwner(userId, resourceOwnerId)) {
            throw new SecurityException("无权访问" + resourceType + "资源");
        }
    }
}
