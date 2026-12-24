package com.example.ht.security;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 后台菜单级权限目录（唯一事实来源）。
 *
 * <p><b>为什么需要它</b>：修复甲方三条要求的第 2 条——「子管理员权限：完整支持分配全部子菜单；
 * 分配完成登录才展示对应菜单，未分配菜单隐藏；后端同步权限校验」。</p>
 *
 * <p>改造前的问题有两层：</p>
 * <ol>
 *   <li>可分配清单只有 38 条"接口簇"级权限码，而侧边栏实际可见菜单有 50 多个。
 *       最典型的是 {@code system:settings} 一个码同时代表「系统设置」+「三方配置」下 14 个页面，
 *       {@code move:config} 一个码代表 4 个搬家页面——管理员在界面上只能整簇勾选，
 *       勾了「短信配置」等于同时给了「域名管理」，做不到"只分配某一个子菜单"；</li>
 *   <li>后端门禁 {@code AdminPathPermissionInterceptor} 里的 path → 权限码映射是手写 if 链，
 *       与前端 {@code layout/index.vue} 的 ROUTE_PERMISSION 各写一份，两边经常对不上：
 *       前端隐藏了菜单但后端仍放行（越权），或后端要求了前端从没出现过的码（页面 403）。</li>
 * </ol>
 *
 * <p><b>本类的职责</b>：把"侧边栏菜单 → 权限码"和"接口路径 → 可接受的权限码"放在同一处声明，
 * 供三处消费：</p>
 * <ul>
 *   <li>{@code AdminPermissionServiceImpl#listAssignablePermissions}：分配界面的可勾选清单；</li>
 *   <li>{@code AdminPathPermissionInterceptor}：后端按接口路径做权限校验；</li>
 *   <li>前端的 {@code src/permission/menuPermissions.js}：按同一套码控制菜单显隐与路由拦截。</li>
 * </ul>
 *
 * <p><b>一个接口可由多个码放行</b>：像 {@code /admin/system-config} 这种通用 KV 接口被多个配置页共用
 * （key 在请求体里，拦截器拿不到），只能按"任一相关菜单权限"放行；这类规则用 {@link Rule#codes}
 * 列出多个码即可。这也是本类用 List 而不是单个 String 的原因。</p>
 *
 * @author ht
 * @since 2026-10-20
 */
public final class AdminPermissionCatalog {

    private AdminPermissionCatalog() {
    }

    /**
     * 通配权限码：表示"只要该管理员被授予了任意一个权限"即可访问。
     *
     * <p>用于确实无法归属到具体菜单的公共接口（如后台各页面共用的文件上传 {@code /admin/local-file}）：
     * 既不能让零权限的子管理员用，也不该因为菜单细分而把上传功能锁死给所有人。</p>
     */
    public static final String ANY_GRANTED = "*";

    /**
     * 可分配菜单项（顺序即管理端分配界面的展示顺序，分组名与侧边栏一级菜单保持一致）。
     */
    public static final class MenuItem {
        private final String code;
        private final String name;
        private final String group;
        private final String description;

        MenuItem(String code, String name, String group, String description) {
            this.code = code;
            this.name = name;
            this.group = group;
            this.description = description;
        }

        public String getCode() {
            return code;
        }

        public String getName() {
            return name;
        }

        public String getGroup() {
            return group;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 接口路径 → 可接受权限码 的规则。按声明顺序匹配，先命中先返回，
     * 因此**具体路径必须写在更宽泛的路径前面**（如 /admin/statistics/hot-products
     * 要写在 /admin/statistics 之前）。
     */
    public static final class Rule {
        private final String pathPrefix;
        private final List<String> codes;

        Rule(String pathPrefix, List<String> codes) {
            this.pathPrefix = pathPrefix;
            this.codes = codes;
        }

        public String getPathPrefix() {
            return pathPrefix;
        }

        public List<String> getCodes() {
            return codes;
        }
    }

    /** 系统设置簇：系统设置页 + 三方配置下所有页面，均可访问通用 KV 配置接口。 */
    private static final List<String> SETTINGS_CLUSTER = Collections.unmodifiableList(Arrays.asList(
            PermissionService.PERM_SYSTEM_SETTINGS,
            PermissionService.PERM_CONFIG_SMS,
            PermissionService.PERM_CONFIG_CLOUD_STORAGE,
            PermissionService.PERM_CONFIG_WECHAT_IDENTIFY,
            PermissionService.PERM_CONFIG_WECHAT,
            PermissionService.PERM_CONFIG_MOVE_NOTIFICATION,
            PermissionService.PERM_CONFIG_MINIAPP_AUTH,
            PermissionService.PERM_CONFIG_MARKETING_DOWNLOAD,
            PermissionService.PERM_CONFIG_MARKETING_FOLLOW,
            PermissionService.PERM_CONFIG_MARKETING_SHARE,
            PermissionService.PERM_CONFIG_CUSTOMER_SERVICE,
            PermissionService.PERM_CONFIG_DOMAIN,
            PermissionService.PERM_CONFIG_PLATFORM_DOMAIN,
            PermissionService.PERM_CONFIG_SHOP_POPULARITY,
            PermissionService.PERM_CONFIG_SHOP_LIST_PAGE_SIZE,
            PermissionService.PERM_CONFIG_SHOP_LINK_DEFAULT));

    private static final List<MenuItem> MENUS;
    private static final List<Rule> RULES;
    private static final Set<String> ALL_CODES;

    static {
        List<MenuItem> menus = new ArrayList<>();

        // ---------------- 数据统计 ----------------
        menus.add(menu(PermissionService.PERM_DASHBOARD_OVERVIEW, "经营概览", "数据统计", "经营概览及平台汇总数据"));
        menus.add(menu(PermissionService.PERM_DASHBOARD_HOT_PRODUCTS, "热销商品", "数据统计", "热销商品排行和明细"));
        menus.add(menu(PermissionService.PERM_DASHBOARD_DEAL_USERS, "交易用户", "数据统计", "交易用户列表及联系方式"));

        // ---------------- 用户管理 ----------------
        menus.add(menu(PermissionService.PERM_USER_LIST, "用户列表", "用户管理", "用户查询、编辑、状态和推荐关系"));
        menus.add(menu(PermissionService.PERM_MERCHANT_MANAGE, "商家管理", "用户管理", "商家资料和店铺管理"));
        menus.add(menu(PermissionService.PERM_AGENT_MANAGE, "代理商管理", "用户管理", "代理商、代理套餐和卡片管理"));
        menus.add(menu(PermissionService.PERM_MERCHANT_ONBOARD, "商家申请审核", "用户管理", "商家入驻申请查看与审核"));

        // ---------------- 商品管理 ----------------
        menus.add(menu(PermissionService.PERM_PRODUCT_CATALOG, "商品管理", "商品管理", "商品、分类、审核和上下架管理"));

        // ---------------- 订单管理 ----------------
        menus.add(menu(PermissionService.PERM_ORDER_LIST, "订单列表", "订单管理", "订单查询和状态流转"));
        menus.add(menu(PermissionService.PERM_ORDER_COMPLAINT, "订单投诉", "订单管理", "投诉单查看与处理"));
        menus.add(menu(PermissionService.PERM_ORDER_REVIEW, "评价管理", "订单管理", "买家评价查看、隐藏与回复"));
        menus.add(menu(PermissionService.PERM_ORDER_REFUND, "退款管理", "订单管理", "退款申请审核与打款"));
        menus.add(menu(PermissionService.PERM_ORDER_INTERVENTION, "介入管理", "订单管理", "订单介入、判决和回复"));

        // ---------------- 财务管理 ----------------
        menus.add(menu(PermissionService.PERM_FINANCE_TRANSACTIONS, "交易记录", "财务管理", "钱包流水和交易记录"));
        menus.add(menu(PermissionService.PERM_FINANCE_SELF_INCOME, "自营收入", "财务管理", "自营收入与提现数据"));
        menus.add(menu(PermissionService.PERM_FINANCE_COMMISSION, "佣金收入", "财务管理", "佣金记录和统计"));
        menus.add(menu(PermissionService.PERM_FINANCE_COMMISSION_WITHDRAWAL, "佣金提现", "财务管理", "佣金提现配置和审核"));
        menus.add(menu(PermissionService.PERM_FINANCE_WITHDRAW_INSTRUCTIONS, "提现说明配置", "财务管理", "自营与佣金提现弹窗说明配置"));
        menus.add(menu(PermissionService.PERM_FINANCE_STATEMENT, "自营对账单", "财务管理", "对账单查看和生成"));
        menus.add(menu(PermissionService.PERM_FINANCE_PAYMENT_INFO, "支付信息", "财务管理", "支付信息与支付统计"));

        // ---------------- 内容与消息 ----------------
        menus.add(menu(PermissionService.PERM_NOTICE_MANAGE, "公告发布", "内容与消息", "买家、卖家公告维护"));
        menus.add(menu(PermissionService.PERM_MESSAGE_CHAT, "用户聊天", "内容与消息", "在线会话与聊天操作"));
        menus.add(menu(PermissionService.PERM_MESSAGE_RECORDS, "聊天记录查询", "内容与消息", "历史消息检索和查看"));
        menus.add(menu(PermissionService.PERM_MESSAGE_NOTIFICATION, "系统消息", "内容与消息", "系统消息配置与发送"));

        // ---------------- 系统设置 ----------------
        menus.add(menu(PermissionService.PERM_SYSTEM_SETTINGS, "系统设置", "系统设置",
                "系统设置页（会员套餐、同步加速、返佣、支付配置、小程序/汇付SDK、自动回复、官网域名、代理商购买、卡密、存储套餐、订单配置、收款码、商品自动转存、正则匹配等页内 Tab）"));
        menus.add(menu(PermissionService.PERM_OPERATION_LOG, "操作日志", "系统设置", "后台操作日志查看与导出"));

        // ---------------- 管理员管理 ----------------
        menus.add(menu(PermissionService.PERM_ADMIN_ACCOUNTS, "管理员权限", "管理员管理", "管理员账号维护和权限分配"));
        menus.add(menu(PermissionService.PERM_ADMIN_ONLINE, "在线人员统计", "管理员管理", "在线管理员查看与强制下线"));
        menus.add(menu(PermissionService.PERM_ADMIN_LOGIN_HISTORY, "登录历史记录", "管理员管理", "管理员登录账号、时间、IP和设备记录查询"));

        // ---------------- 三方配置 ----------------
        menus.add(menu(PermissionService.PERM_CONFIG_SMS, "短信配置", "三方配置", "短信通道与模板配置"));
        menus.add(menu(PermissionService.PERM_CONFIG_CLOUD_STORAGE, "云储配置", "三方配置", "对象存储（云存储）参数配置"));
        menus.add(menu(PermissionService.PERM_CONFIG_WECHAT_IDENTIFY, "微信识别", "三方配置", "微信内容安全/识别参数配置"));
        menus.add(menu(PermissionService.PERM_CONFIG_WECHAT, "微信配置", "三方配置", "公众号/开放平台参数配置"));
        menus.add(menu(PermissionService.PERM_CONFIG_MOVE_NOTIFICATION, "搬家通知配置", "三方配置", "搬家完成通知模板与开关"));
        menus.add(menu(PermissionService.PERM_CONFIG_MINIAPP_AUTH, "小程序授权", "三方配置", "小程序授权与 URL Scheme 配置"));
        menus.add(menu(PermissionService.PERM_CONFIG_MARKETING_DOWNLOAD, "客户端下载", "三方配置", "客户端下载页配置"));
        menus.add(menu(PermissionService.PERM_CONFIG_MARKETING_FOLLOW, "公众号关注", "三方配置", "公众号关注引导配置"));
        menus.add(menu(PermissionService.PERM_CONFIG_MARKETING_SHARE, "分享配置", "三方配置", "分享卡片/场景配置"));
        menus.add(menu(PermissionService.PERM_CONFIG_CUSTOMER_SERVICE, "客服配置", "三方配置", "展示联系方式与客服跳转链接配置"));
        menus.add(menu(PermissionService.PERM_CONFIG_DOMAIN, "自定义域名", "三方配置", "自定义域名审核与操作历史"));
        menus.add(menu(PermissionService.PERM_CONFIG_PLATFORM_DOMAIN, "域名管理", "三方配置", "平台域名增删改查"));
        menus.add(menu(PermissionService.PERM_CONFIG_SHOP_POPULARITY, "店铺人气配置", "三方配置", "店铺人气值规则配置"));
        menus.add(menu(PermissionService.PERM_CONFIG_SHOP_LIST_PAGE_SIZE, "店铺列表分页配置", "三方配置", "店铺商品列表每页条数配置"));
        menus.add(menu(PermissionService.PERM_CONFIG_SHOP_LINK_DEFAULT, "H5平台链接", "三方配置", "外链店铺默认链接配置"));

        // ---------------- 搜图与同步 ----------------
        menus.add(menu(PermissionService.PERM_IMAGE_SEARCH_SERVICE, "搜图服务", "搜图与同步", "搜图服务节点配置和探活"));
        menus.add(menu(PermissionService.PERM_IMAGE_SEARCH_STATS, "搜图同步统计", "搜图与同步", "商品、图片和用户同步统计"));
        menus.add(menu(PermissionService.PERM_IMAGE_SEARCH_WORKERS, "Worker同步统计", "搜图与同步", "Worker节点和吞吐统计"));
        menus.add(menu(PermissionService.PERM_IMAGE_SEARCH_CONFIG, "同步参数配置", "搜图与同步", "搜图同步运行参数配置"));
        menus.add(menu(PermissionService.PERM_SYNC_RULES, "商品同步规则", "搜图与同步", "商品同步规则维护"));
        menus.add(menu(PermissionService.PERM_SYNC_TASKS, "自动转存任务", "搜图与同步", "自动转存任务查看"));
        menus.add(menu(PermissionService.PERM_MOVE_ONE_CLICK, "一键搬家配置", "搜图与同步", "一键搬家任务配置"));
        menus.add(menu(PermissionService.PERM_MOVE_FETCH_CONFIG, "搬家抓取源配置", "搜图与同步", "搬家抓取源与队列配置"));
        menus.add(menu(PermissionService.PERM_MOVE_AUTO_SCAN, "自动搬家扫描配置", "搜图与同步", "自动搬家扫描规则配置"));
        menus.add(menu(PermissionService.PERM_MOVE_API_TOKEN, "商品抓取配置", "搜图与同步", "外部商品抓取接口令牌配置"));

        // ---------------- 搜索运维 ----------------
        menus.add(menu(PermissionService.PERM_ES_COLLECT, "ES采集配置", "搜索运维", "ES采集参数和全量同步"));
        menus.add(menu(PermissionService.PERM_ES_STATS, "ES同步统计", "搜索运维", "ES同步进度和统计"));
        menus.add(menu(PermissionService.PERM_ES_FALLBACK, "ES兜底巡检状态", "搜索运维", "ES兜底队列和巡检状态"));
        menus.add(menu(PermissionService.PERM_OCR_STATS, "OCR识别统计", "搜索运维", "OCR识别统计"));
        menus.add(menu(PermissionService.PERM_TRANSFER_OCR_STATS, "转存OCR识别统计", "搜索运维", "转存任务OCR统计"));

        // ---------------- 数据 ----------------
        menus.add(menu(PermissionService.PERM_DATA_EXPORT, "数据导出", "数据", "审计日志导出/财务导出等数据导出类操作"));

        MENUS = Collections.unmodifiableList(menus);

        Set<String> codes = new LinkedHashSet<>();
        for (MenuItem item : menus) {
            codes.add(item.getCode());
        }
        ALL_CODES = Collections.unmodifiableSet(codes);

        List<Rule> rules = new ArrayList<>();

        // ================= 管理员账号 =================
        rules.add(rule("/admin/login-history", PermissionService.PERM_ADMIN_LOGIN_HISTORY));
        rules.add(rule("/admin/online-sessions", PermissionService.PERM_ADMIN_ONLINE));
        rules.add(rule("/administrator", PermissionService.PERM_ADMIN_ACCOUNTS));

        // ================= 数据统计 =================
        rules.add(rule("/admin/statistics/hot-products/deal-users", PermissionService.PERM_DASHBOARD_DEAL_USERS));
        rules.add(rule("/admin/statistics/hot-products", PermissionService.PERM_DASHBOARD_HOT_PRODUCTS));
        rules.add(rule("/admin/statistics/deal-users", PermissionService.PERM_DASHBOARD_DEAL_USERS));
        rules.add(rule("/admin/statistics", PermissionService.PERM_DASHBOARD_OVERVIEW));
        rules.add(rule("/admin/dashboard", PermissionService.PERM_DASHBOARD_OVERVIEW));
        // 店铺统计接口同时服务「经营概览」与「店铺人气配置」两个菜单
        rules.add(rule("/admin/shop-stat", PermissionService.PERM_DASHBOARD_OVERVIEW,
                PermissionService.PERM_CONFIG_SHOP_POPULARITY));

        // ================= 用户 / 商家 / 代理 =================
        rules.add(rule("/admin/merchant-onboard", PermissionService.PERM_MERCHANT_ONBOARD));
        rules.add(rule("/admin/merchant", PermissionService.PERM_MERCHANT_MANAGE));
        rules.add(rule("/admin/agent", PermissionService.PERM_AGENT_MANAGE));
        rules.add(rule("/admin/package-card", PermissionService.PERM_AGENT_MANAGE));
        rules.add(rule("/admin/member-agent-card", PermissionService.PERM_AGENT_MANAGE));
        rules.add(rule("/admin/newdata/package-card", PermissionService.PERM_AGENT_MANAGE));
        rules.add(rule("/admin/user", PermissionService.PERM_USER_LIST));

        // ================= 商品 / 订单 =================
        rules.add(rule("/admin/product-sync-services", PermissionService.PERM_SYNC_RULES, PermissionService.PERM_SYNC_TASKS));
        rules.add(rule("/admin/review", PermissionService.PERM_ORDER_REVIEW, PermissionService.PERM_PRODUCT_CATALOG));
        rules.add(rule("/admin/product", PermissionService.PERM_PRODUCT_CATALOG));
        rules.add(rule("/admin/category", PermissionService.PERM_PRODUCT_CATALOG));
        rules.add(rule("/admin/audit", PermissionService.PERM_PRODUCT_CATALOG));
        rules.add(rule("/admin/product-doc-index", PermissionService.PERM_PRODUCT_CATALOG));
        rules.add(rule("/admin/complaint-order", PermissionService.PERM_ORDER_COMPLAINT, PermissionService.PERM_ORDER_REFUND));
        rules.add(rule("/admin/intervention", PermissionService.PERM_ORDER_INTERVENTION));
        rules.add(rule("/admin/refund", PermissionService.PERM_ORDER_REFUND));
        rules.add(rule("/admin/order", PermissionService.PERM_ORDER_LIST));

        // ================= 财务 =================
        rules.add(rule("/admin/withdraw-instructions", PermissionService.PERM_FINANCE_WITHDRAW_INSTRUCTIONS));
        rules.add(rule("/admin/commission/withdraw", PermissionService.PERM_FINANCE_COMMISSION_WITHDRAWAL));
        rules.add(rule("/admin/commission", PermissionService.PERM_FINANCE_COMMISSION));
        rules.add(rule("/admin/daily-statement", PermissionService.PERM_FINANCE_STATEMENT));
        rules.add(rule("/admin/payment-info", PermissionService.PERM_FINANCE_PAYMENT_INFO));
        rules.add(rule("/admin/payment-channel", PermissionService.PERM_FINANCE_PAYMENT_INFO));
        rules.add(rule("/admin/payment", PermissionService.PERM_FINANCE_PAYMENT_INFO));
        rules.add(rule("/admin/withdrawal", PermissionService.PERM_FINANCE_SELF_INCOME));
        rules.add(rule("/admin/wallet", PermissionService.PERM_FINANCE_TRANSACTIONS));
        rules.add(rule("/admin/finance", PermissionService.PERM_FINANCE_TRANSACTIONS));

        // ================= 内容与消息 =================
        rules.add(rule("/admin/article", PermissionService.PERM_NOTICE_MANAGE));
        rules.add(rule("/admin/chat/messages/search", PermissionService.PERM_MESSAGE_RECORDS));
        rules.add(rule("/admin/chat", PermissionService.PERM_MESSAGE_CHAT));
        rules.add(rule("/admin/reply", PermissionService.PERM_MESSAGE_NOTIFICATION));
        // 收件箱的"发系统通知/发公告"接口没有 /admin 前缀，但带 @AdminRequired 注解，
        // 分别归属「系统消息」和「公告发布」两个菜单。
        rules.add(rule("/inbox/system-notification", PermissionService.PERM_MESSAGE_NOTIFICATION));
        rules.add(rule("/inbox/announcement", PermissionService.PERM_NOTICE_MANAGE));

        // ================= 搜图与同步 =================
        rules.add(rule("/admin/image-search-services/sync/config", PermissionService.PERM_IMAGE_SEARCH_CONFIG));
        rules.add(rule("/admin/image-search-services/sync/workers", PermissionService.PERM_IMAGE_SEARCH_WORKERS));
        rules.add(rule("/admin/image-search-services/sync", PermissionService.PERM_IMAGE_SEARCH_STATS));
        rules.add(rule("/admin/image-search-services", PermissionService.PERM_IMAGE_SEARCH_SERVICE));
        rules.add(rule("/admin/sync-rules/tasks", PermissionService.PERM_SYNC_TASKS));
        rules.add(rule("/admin/sync-rules/items", PermissionService.PERM_SYNC_TASKS));
        rules.add(rule("/admin/sync-rules", PermissionService.PERM_SYNC_RULES));
        // 同步加速页是系统设置里的 Tab，同时服务于同步规则维护，两码都放行
        rules.add(rule("/admin/sync-boost", PermissionService.PERM_SYSTEM_SETTINGS, PermissionService.PERM_SYNC_RULES));

        // ================= 搬家（含无 /admin 前缀的历史路径） =================
        rules.add(rule("/api_move/move/admin/ocr-stats", PermissionService.PERM_TRANSFER_OCR_STATS));
        rules.add(rule("/api_move/move/admin", PermissionService.PERM_MOVE_ONE_CLICK, PermissionService.PERM_MOVE_FETCH_CONFIG,
                PermissionService.PERM_MOVE_AUTO_SCAN, PermissionService.PERM_MOVE_API_TOKEN, PermissionService.PERM_MOVE_CONFIG));
        rules.add(rule("/api/move/admin", PermissionService.PERM_MOVE_ONE_CLICK, PermissionService.PERM_MOVE_FETCH_CONFIG,
                PermissionService.PERM_MOVE_AUTO_SCAN, PermissionService.PERM_MOVE_API_TOKEN, PermissionService.PERM_MOVE_CONFIG));
        rules.add(rule("/move/admin", PermissionService.PERM_MOVE_ONE_CLICK, PermissionService.PERM_MOVE_FETCH_CONFIG,
                PermissionService.PERM_MOVE_AUTO_SCAN, PermissionService.PERM_MOVE_API_TOKEN, PermissionService.PERM_MOVE_CONFIG));

        // ================= 搜索运维 =================
        rules.add(rule("/admin/es-collect", PermissionService.PERM_ES_COLLECT));
        rules.add(rule("/admin/dynamic", PermissionService.PERM_ES_COLLECT));
        rules.add(rule("/admin/es-sync-stats", PermissionService.PERM_ES_STATS));
        rules.add(rule("/admin/es-fallback", PermissionService.PERM_ES_FALLBACK));
        rules.add(rule("/ocr/transfer-stats", PermissionService.PERM_TRANSFER_OCR_STATS));
        rules.add(rule("/ocr/stats", PermissionService.PERM_OCR_STATS));

        // ================= 三方配置 =================
        rules.add(rule("/admin/wx-open-config", PermissionService.PERM_CONFIG_WECHAT, PermissionService.PERM_CONFIG_MINIAPP_AUTH));
        rules.add(rule("/admin/urlscheme-config", PermissionService.PERM_CONFIG_MINIAPP_AUTH, PermissionService.PERM_CONFIG_WECHAT));
        rules.add(rule("/admin/sms-config", PermissionService.PERM_CONFIG_SMS));
        rules.add(rule("/admin/shop-link-domains", PermissionService.PERM_CONFIG_DOMAIN,
                PermissionService.PERM_CONFIG_PLATFORM_DOMAIN, PermissionService.PERM_CONFIG_SHOP_LINK_DEFAULT));
        rules.add(rule("/admin/domain", PermissionService.PERM_CONFIG_DOMAIN, PermissionService.PERM_CONFIG_PLATFORM_DOMAIN));
        rules.add(rule("/admin/move-notification-config", PermissionService.PERM_CONFIG_MOVE_NOTIFICATION));
        rules.add(rule("/admin/jiguang-push-config", PermissionService.PERM_SYSTEM_SETTINGS,
                PermissionService.PERM_CONFIG_WECHAT, PermissionService.PERM_CONFIG_MINIAPP_AUTH));
        rules.add(rule("/marketing-config", PermissionService.PERM_CONFIG_MARKETING_DOWNLOAD,
                PermissionService.PERM_CONFIG_MARKETING_FOLLOW, PermissionService.PERM_CONFIG_MARKETING_SHARE,
                PermissionService.PERM_CONFIG_CUSTOMER_SERVICE));
        rules.add(rule("/admin/marketing-config", PermissionService.PERM_CONFIG_MARKETING_DOWNLOAD,
                PermissionService.PERM_CONFIG_MARKETING_FOLLOW, PermissionService.PERM_CONFIG_MARKETING_SHARE,
                PermissionService.PERM_CONFIG_CUSTOMER_SERVICE));

        // 通用 KV 配置接口：key 在请求体里，拦截器读不到，只能"任一配置类权限"放行
        rules.add(rule("/admin/system-config", SETTINGS_CLUSTER));
        rules.add(rule("/config/shop-list-page-size", PermissionService.PERM_CONFIG_SHOP_LIST_PAGE_SIZE));

        // ================= 系统设置 / 日志 =================
        rules.add(rule("/admin/logs", PermissionService.PERM_OPERATION_LOG, PermissionService.PERM_SYSTEM_SETTINGS));
        rules.add(rule("/admin/audit-log", PermissionService.PERM_OPERATION_LOG, PermissionService.PERM_SYSTEM_SETTINGS));

        // ================= 后台公共接口 =================
        // 各页面共用的上传/本地文件接口：只要该管理员有任意一项权限即可用（零权限的子管理员不可用）
        rules.add(rule("/admin/local-file", ANY_GRANTED));
        rules.add(rule("/local-file", ANY_GRANTED));

        // 系统设置页及其页内 Tab 用到的其余接口
        rules.add(rule("/admin/config", SETTINGS_CLUSTER));
        rules.add(rule("/admin/benefits", SETTINGS_CLUSTER));
        rules.add(rule("/admin/cards", SETTINGS_CLUSTER));
        rules.add(rule("/admin/membership", SETTINGS_CLUSTER));
        rules.add(rule("/admin/level", SETTINGS_CLUSTER));
        rules.add(rule("/admin/card-secret", SETTINGS_CLUSTER));
        rules.add(rule("/admin/package", SETTINGS_CLUSTER));
        rules.add(rule("/admin/storage-package", SETTINGS_CLUSTER));
        rules.add(rule("/admin/storage", SETTINGS_CLUSTER));
        rules.add(rule("/admin/field-validation", SETTINGS_CLUSTER));
        rules.add(rule("/admin/text-regex-config", SETTINGS_CLUSTER));
        rules.add(rule("/admin/feature-entries", PermissionService.PERM_SYSTEM_SETTINGS));
        rules.add(rule("/admin/service-health", PermissionService.PERM_SYSTEM_SETTINGS));

        RULES = Collections.unmodifiableList(rules);
    }

    private static MenuItem menu(String code, String name, String group, String description) {
        return new MenuItem(code, name, group, description);
    }

    private static Rule rule(String pathPrefix, String... codes) {
        return new Rule(pathPrefix, Collections.unmodifiableList(Arrays.asList(codes)));
    }

    private static Rule rule(String pathPrefix, List<String> codes) {
        return new Rule(pathPrefix, codes);
    }

    /** 可分配菜单清单（顺序即界面展示顺序）。 */
    public static List<MenuItem> menus() {
        return MENUS;
    }

    /** 全部可分配权限码。 */
    public static List<String> allCodes() {
        return new ArrayList<>(ALL_CODES);
    }

    /** 是否为当前目录内的有效权限码（用于保存时校验）。 */
    public static boolean isKnownCode(String code) {
        return code != null && ALL_CODES.contains(code);
    }

    /**
     * 解析某个后台接口路径对应的可接受权限码。
     *
     * @param path 去掉 context-path 与 /api 前缀后的路径
     * @return 可接受的权限码列表（任一满足即放行）；无匹配规则时返回 {@link #SETTINGS_CLUSTER}
     */
    public static List<String> codesForPath(String path) {
        for (Rule rule : RULES) {
            if (matches(path, rule.getPathPrefix())) {
                return rule.getCodes();
            }
        }
        // 兜底：与改造前一致，未登记的后台接口按"系统设置簇"处理，避免新增接口无人可访问；
        // 真正的兜底记录由拦截器打 warn 日志，便于补齐规则。
        return SETTINGS_CLUSTER;
    }

    /** 该路径是否已登记过规则（拦截器据此对"漏登记"的后台接口打 warn 日志）。 */
    public static boolean hasExplicitRule(String path) {
        for (Rule rule : RULES) {
            if (matches(path, rule.getPathPrefix())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 前缀匹配：要求按路径段边界对齐，避免 "/admin/order" 误命中 "/admin/orderxxx"。
     */
    private static boolean matches(String path, String prefix) {
        if (path == null) {
            return false;
        }
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }
}
