package com.example.ht.newdata.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.common.PageResult;
import com.example.ht.membership.dto.MembershipSystemConfigDTO;
import com.example.ht.membership.dto.MembershipSystemConfigVO;
import com.example.ht.newdata.dto.MiniProgramLaunchConfigDTO;
import com.example.ht.newdata.dto.MiniProgramLaunchConfigVO;
import com.example.ht.newdata.dto.PaymentCodeConfigVO;
import com.example.ht.newdata.dto.OrderIdentityApiConfigDTO;
import com.example.ht.newdata.dto.OrderIdentityApiConfigVO;
import com.example.ht.newdata.dto.MoveTaskQueueConfigDTO;
import com.example.ht.newdata.dto.MoveTaskQueueConfigVO;
import com.example.ht.newdata.dto.ProductFetchConfigDTO;
import com.example.ht.newdata.dto.ProductFetchConfigVO;
import com.example.ht.newdata.dto.ShopListPageSizeConfigDTO;
import com.example.ht.newdata.dto.ShopListPageSizeConfigVO;
import com.example.ht.newdata.dto.SiteMetaConfigVO;
import com.example.ht.newdata.entity.SystemConfig;
import com.example.ht.newdata.mapper.SystemConfigMapper;
import com.example.ht.newdata.service.SystemConfigService;
import com.example.ht.payment.config.PlatformPaymentConfigCache;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 系统配置表Service实现类
 * 
 * @update BlackJack 2026-01-12 添加会员系统配置相关方法实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemConfigServiceImpl extends ServiceImpl<SystemConfigMapper, SystemConfig> implements SystemConfigService {

    @Lazy
    @Autowired
    private PlatformPaymentConfigCache platformPaymentConfigCache;

    /**
     * 系统基础域名本地开发覆盖项。仅当显式设置 sys.base-domain（本地联调注入
     * --sys.base-domain=http://127.0.0.1:9999）时生效；生产不配置，行为与之前完全一致。
     */
    @org.springframework.beans.factory.annotation.Value("${sys.base-domain:}")
    private String baseDomainOverride;

    /** 显式覆盖文件访问地址；默认不启用，不改变API域名及支付、入驻回调地址。 */
    @org.springframework.beans.factory.annotation.Value("${sys.file-base-url:}")
    private String fileBaseUrlOverride;

    // ==================== 会员系统配置常量 ====================
    
    /** 代理商功能开关配置键 */
    private static final String CONFIG_KEY_AGENT_ENABLED = "agent_enabled";
    
    /** 返佣功能开关配置键 */
    private static final String CONFIG_KEY_COMMISSION_ENABLED = "commission_enabled";
    
    /** 提现审核开关配置键 */
    private static final String CONFIG_KEY_WITHDRAWAL_REVIEW_ENABLED = "withdrawal_review_enabled";
    
    /** 提现审核阈值配置键 */
    private static final String CONFIG_KEY_WITHDRAWAL_REVIEW_THRESHOLD = "withdrawal_review_threshold";
    
    /** 配置分组：会员系统 */
    private static final int CONFIG_GROUP_MEMBERSHIP = 7;
    
    /** 默认提现审核阈值 */
    private static final BigDecimal DEFAULT_WITHDRAWAL_THRESHOLD = new BigDecimal("1000.00");

    /** 系统基础域名配置键 */
    private static final String CONFIG_KEY_BASE_DOMAIN = "base_domain";

    /** 小程序拉起配置分组 */
    private static final int CONFIG_GROUP_MINI_PROGRAM_LAUNCH = 13;
    private static final String CONFIG_KEY_MINI_PROGRAM_APP_ID = "mini_program_app_id";
    private static final String CONFIG_KEY_MINI_PROGRAM_ORIGINAL_ID = "mini_program_original_id";
    private static final String CONFIG_KEY_MINI_PROGRAM_PAYMENT_MERCHANT_NAME = "mini_program_payment_merchant_name";
    private static final String CONFIG_KEY_MINI_PROGRAM_LAUNCH_TYPE = "mini_program_launch_type";

    /** 收款码配置（group=12） */
    private static final String CONFIG_KEY_PAYMENT_CODE_APP_ID = "payment_code_app_id";
    private static final String CONFIG_KEY_PAYMENT_CODE_DOMAIN = "payment_code_domain";

    /** 搬家任务队列配置分组 */
    private static final int CONFIG_GROUP_MOVE_TASK_QUEUE = 14;
    private static final String CONFIG_KEY_MOVE_TASK_QUEUE_MAX_PARALLEL_TASKS = "move_task_queue_max_parallel_tasks";
    private static final String CONFIG_KEY_MOVE_TASK_QUEUE_BATCH_SIZE = "move_task_queue_batch_size";
    private static final String CONFIG_KEY_MOVE_TASK_QUEUE_BATCH_SLEEP_MS = "move_task_queue_batch_sleep_ms";
    private static final int DEFAULT_MOVE_TASK_QUEUE_MAX_PARALLEL_TASKS = 1;
    private static final int DEFAULT_MOVE_TASK_QUEUE_BATCH_SIZE = 100;
    private static final long DEFAULT_MOVE_TASK_QUEUE_BATCH_SLEEP_MS = 500L;

    /** 商品抓取配置分组 */
    private static final int CONFIG_GROUP_PRODUCT_FETCH = 15;
    private static final String CONFIG_KEY_PRODUCT_FETCH_API_BASE = "product_fetch_api_base";
    private static final String CONFIG_KEY_PRODUCT_FETCH_NEW_API_BASE = "product_fetch_new_api_base";
    private static final String CONFIG_KEY_PRODUCT_FETCH_TAGS_API = "product_fetch_tags_api";
    private static final String CONFIG_KEY_PRODUCT_FETCH_SEARCH_API_BASE = "product_fetch_search_api_base";
    private static final String CONFIG_KEY_PRODUCT_FETCH_COOKIE = "product_fetch_cookie";
    private static final String DEFAULT_PRODUCT_FETCH_API_BASE = "https://www.wecatalog.cn/album/personal/all?startDate=&endDate=&slipType=1&requestDataType=";
    private static final String DEFAULT_PRODUCT_FETCH_NEW_API_BASE = "https://www.wecatalog.cn/album/personal/new?startDate=&endDate=&slipType=1&requestDataType=";
    private static final String DEFAULT_PRODUCT_FETCH_TAGS_API = "https://www.wecatalog.cn/commodity/tags?transLang=zh&hasVideo=0&hideUnCategorized=true&albumId=";
    private static final String DEFAULT_PRODUCT_FETCH_SEARCH_API_BASE = "https://www.wecatalog.cn/commoditysearch/api/v3/search/personal";
    private static final String DEFAULT_PRODUCT_FETCH_COOKIE = "token=Mzk4MDk3Q0E5RTZCN0I1MkYwMTYwNDlCQUNFNkQ5QzVFOEZCOTI1OEEwOTA2MDc0QzUzRTVCNDVDMTg1RTgzRTZBNTY1MTZDQTNFNDFCRkI2ODZGRTgxRjQxRDU3MEZD;" +
            " sajssdk_2015_cross_new_user=1;" +
            " sensorsdata2015jssdkcross=%7B%22distinct_id%22%3A%2219d06498a1a12e3-0308d971254b384-27604a30-329160-19d06498a1b19ef%22%2C%22first_id%22%3A%22%22%2C%22props%22%3A%7B%22%24latest_traffic_source_type%22%3A%22%E7%9B%B4%E6%8E%A5%E6%B5%81%E9%87%8F%22%2C%22%24latest_search_keyword%22%3A%22%E6%9C%AA%E5%8F%96%E5%88%B0%E5%80%BC_%E7%9B%B4%E6%8E%A5%E6%89%93%E5%BC%80%22%2C%22%24latest_referrer%22%3A%22%22%7D%2C%22identities%22%3A%22eyIkaWRlbnRpdHlfY29va2llX2lkIjoiMTlkMDY0OThhMWExMmUzLTAzMDhkOTcxMjU0YjM4NC0yNzYwNGEzMC0zMjkxNjAtMTlkMDY0OThhMWIxOWVmIn0%3D%22%2C%22history_login_id%22%3A%7B%22name%22%3A%22%22%2C%22value%22%3A%22%22%7D%2C%22%24device_id%22%3A%2219d06498a1a12e3-0308d971254b384-27604a30-329160-19d06498a1b19ef%22%7D";

    /** 店铺商品列表（风格4 列表式）每页条数配置分组 */
    private static final int CONFIG_GROUP_SHOP_LIST = 16;
    private static final String CONFIG_KEY_SHOP_LIST_PINNED_PAGE_SIZE = "shop_list_pinned_page_size";
    private static final String CONFIG_KEY_SHOP_LIST_NORMAL_PAGE_SIZE = "shop_list_normal_page_size";

    /** 订单清关实名 API 配置（仅免费服务商） */
    private static final int CONFIG_GROUP_ORDER_IDENTITY = 17;
    private static final String CONFIG_KEY_ORDER_IDENTITY_PROVIDER = "order_identity_api_provider";
    private static final String CONFIG_KEY_ORDER_IDENTITY_ENABLED = "order_identity_api_enabled";
    private static final String ORDER_IDENTITY_PROVIDER_LOCAL = "LOCAL";
    private static final int DEFAULT_SHOP_LIST_PINNED_PAGE_SIZE = 10;
    private static final int DEFAULT_SHOP_LIST_NORMAL_PAGE_SIZE = 10;
    /** 每页条数允许的最小值 / 最大值，越界值收敛到此区间 */
    private static final int MIN_SHOP_LIST_PAGE_SIZE = 1;
    private static final int MAX_SHOP_LIST_PAGE_SIZE = 100;
    /**
     * 「每页条数」配置的进程内缓存 TTL。
     * 小程序店铺页把 GET /config/shop-list-page-size 放在首屏关键路径上 await，
     * 而 getConfigValueByKey 每次都直连数据库，单次 200ms~1s+，等于把商品列表和
     * 置顶两个请求整体往后推。该配置改动极少，做 5 分钟进程内缓存即可；
     * 任一配置写操作都会调用 refreshAllConfigCaches() 主动失效。
     */
    private static final long SHOP_LIST_PAGE_SIZE_CACHE_TTL_MS = 5 * 60 * 1000L;
    private volatile ShopListPageSizeConfigVO shopListPageSizeCache;
    private volatile long shopListPageSizeCacheAt = 0L;

    @Override
    public PageResult<SystemConfig> getSystemConfigList(Integer page, Integer pageSize, Integer group) {
        log.info("查询系统配置列表，页码：{}，每页数量：{}，分组：{}", page, pageSize, group);
        
        LambdaQueryWrapper<SystemConfig> queryWrapper = new LambdaQueryWrapper<>();
        if (group != null) {
            queryWrapper.eq(SystemConfig::getGroupData, group);
        }
        queryWrapper.orderByDesc(SystemConfig::getUpdateTime);
        
        Page<SystemConfig> configPage = this.page(new Page<>(page, pageSize), queryWrapper);
        
        return new PageResult<>(configPage.getRecords(),configPage.getTotal());
    }

    @Override
    public String getConfigValueByKey(String configKey) {
        log.info("根据配置键获取配置值，配置键：{}", configKey);
        
        if (!StringUtils.hasText(configKey)) {
            log.warn("配置键为空");
            return null;
        }
        
        SystemConfig systemConfig = baseMapper.findByConfigKey(configKey);
        return systemConfig != null ? systemConfig.getConfigValue() : null;
    }

    @Override
    public List<SystemConfig> getConfigsByGroup(Integer group) {
        log.info("根据分组获取配置列表，分组：{}", group);
        
        if (group == null) {
            log.warn("分组为空");
            return null;
        }
        
        return baseMapper.findByGroup(group);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean addSystemConfig(SystemConfig systemConfig) {
        log.info("添加系统配置，配置键：{}", systemConfig.getConfigKey());
        
        // 参数验证
        if (!StringUtils.hasText(systemConfig.getConfigKey())) {
            log.warn("配置键不能为空");
            return false;
        }
        
        // 检查配置键是否已存在
        SystemConfig existingConfig = baseMapper.findByConfigKey(systemConfig.getConfigKey());
        if (existingConfig != null) {
            log.warn("配置键已存在：{}", systemConfig.getConfigKey());
            return false;
        }
        
        boolean result = this.save(systemConfig);
        if (result) {
            refreshAllConfigCaches();
        }
        return result;
    }

    @Override
    @Transactional
    public boolean addSystemConfigBatch(List<SystemConfig> systemConfigs) {
        try {
            // 批量插入
            saveBatch(systemConfigs);
            refreshAllConfigCaches();
            return true;
        } catch (Exception e) {
            log.error("批量添加系统配置失败", e);
            return false;
        }
    }

    @Override
    @Transactional
    public boolean updateSystemConfigBatch(List<SystemConfig> systemConfigs) {
        try {
            for (SystemConfig config : systemConfigs) {
                // 根据configKey查询现有配置
                QueryWrapper<SystemConfig> queryWrapper = new QueryWrapper<>();
                queryWrapper.eq("config_key", config.getConfigKey());
                SystemConfig existingConfig = getOne(queryWrapper);

                if (existingConfig != null) {
                    // 更新现有配置的值
                    existingConfig.setConfigValue(config.getConfigValue());
                    // 【2026-10-30 修复｜「官网设置保存成功，刷新后没有数据」】
                    // 背景：管理端「官网设置」等页面是按分组读配置的（GET /admin/system-config/by-group/3），
                    //      而早期前端保存时只提交了 configKey + configValue，本方法的新增分支把这些行插成了
                    //      group_data = NULL，于是「按分组查」永远查不到 → 用户看到「保存成功但刷新无数据」。
                    // 修法：更新既有行时，仅当【现有分组为空】且【入参明确带了分组】才补上分组；
                    //      绝不覆盖已有分组，避免支付/小程序等页面误改其它配置的分组。
                    // 幂等性：补过一次后现有分组不再为空，后续调用不会重复改写。
                    if (existingConfig.getGroupData() == null && config.getGroupData() != null) {
                        existingConfig.setGroupData(config.getGroupData());
                        log.info("补齐系统配置分组：configKey={}, groupData={}", config.getConfigKey(), config.getGroupData());
                    }
                    updateById(existingConfig);
                } else {
                    // 如果不存在则新增（分组等字段取入参，前端需显式提交 groupData）
                    save(config);
                }
            }
            refreshAllConfigCaches();
            return true;
        } catch (Exception e) {
            log.error("批量更新系统配置失败", e);
            return false;
        }
    }



    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateSystemConfig(SystemConfig systemConfig) {
        log.info("更新系统配置，配置ID：{}", systemConfig.getId());
        
        // 参数验证
        if (systemConfig.getId() == null) {
            log.warn("配置ID不能为空");
            return false;
        }
        
        // 检查配置是否存在
        SystemConfig existingConfig = this.getById(systemConfig.getId());
        if (existingConfig == null) {
            log.warn("配置不存在，ID：{}", systemConfig.getId());
            return false;
        }
        
        // 检查配置键是否已被其他记录使用
        if (StringUtils.hasText(systemConfig.getConfigKey()) && 
                !systemConfig.getConfigKey().equals(existingConfig.getConfigKey())) {
            SystemConfig configByKey = baseMapper.findByConfigKey(systemConfig.getConfigKey());
            if (configByKey != null) {
                log.warn("配置键已存在：{}", systemConfig.getConfigKey());
                return false;
            }
        }
        
        boolean result = this.updateById(systemConfig);
        if (result) {
            refreshAllConfigCaches();
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteSystemConfig(Long id) {
        log.info("删除系统配置，配置ID：{}", id);
        
        if (id == null) {
            log.warn("配置ID不能为空");
            return false;
        }
        
        // 检查配置是否存在
        /*if (!this.existsById(id)) {
            log.warn("配置不存在，ID：{}", id);
            return false;
        }*/
        
        boolean result = this.removeById(id);
        if (result) {
            refreshAllConfigCaches();
        }
        return result;
    }

    @Override
    public Map<String, String> getAllConfigMap() {
        log.info("获取所有配置的键值对");
        
        List<SystemConfig> configList = baseMapper.findAll();
        Map<String, String> configMap = new HashMap<>();
        
        for (SystemConfig config : configList) {
            configMap.put(config.getConfigKey(), config.getConfigValue());
        }
        
        return configMap;
    }

    @Override
    public MiniProgramLaunchConfigVO getMiniProgramLaunchConfig() {
        return MiniProgramLaunchConfigVO.builder()
                .appId(getConfigValueByKey(CONFIG_KEY_MINI_PROGRAM_APP_ID))
                .originalId(getConfigValueByKey(CONFIG_KEY_MINI_PROGRAM_ORIGINAL_ID))
                .paymentMerchantName(getConfigValueByKey(CONFIG_KEY_MINI_PROGRAM_PAYMENT_MERCHANT_NAME))
                .launchType(parseLaunchType(getConfigValueByKey(CONFIG_KEY_MINI_PROGRAM_LAUNCH_TYPE)))
                .build();
    }

    @Override
    public PaymentCodeConfigVO getPaymentCodeConfig() {
        return PaymentCodeConfigVO.builder()
                .appId(getConfigValueByKey(CONFIG_KEY_PAYMENT_CODE_APP_ID))
                .domain(getConfigValueByKey(CONFIG_KEY_PAYMENT_CODE_DOMAIN))
                .build();
    }

    @Override
    public OrderIdentityApiConfigVO getOrderIdentityApiConfig() {
        String provider = getConfigValueByKey(CONFIG_KEY_ORDER_IDENTITY_PROVIDER);
        if (provider == null || provider.trim().isEmpty()) {
            provider = ORDER_IDENTITY_PROVIDER_LOCAL;
        }
        provider = provider.trim().toUpperCase();
        // 收费服务商一律回退本地免费校验，避免误启用
        if (!ORDER_IDENTITY_PROVIDER_LOCAL.equals(provider)) {
            provider = ORDER_IDENTITY_PROVIDER_LOCAL;
        }
        String enabledRaw = getConfigValueByKey(CONFIG_KEY_ORDER_IDENTITY_ENABLED);
        boolean enabled = enabledRaw == null || enabledRaw.trim().isEmpty()
                || "true".equalsIgnoreCase(enabledRaw.trim())
                || "1".equals(enabledRaw.trim());

        List<OrderIdentityApiConfigVO.ProviderOption> options = new ArrayList<>();
        options.add(OrderIdentityApiConfigVO.ProviderOption.builder()
                .code(ORDER_IDENTITY_PROVIDER_LOCAL)
                .name("本地校验（免费）")
                .description("校验姓名非空与身份证号格式/校验位，不调用收费第三方接口")
                .free(true)
                .build());

        return OrderIdentityApiConfigVO.builder()
                .provider(provider)
                .enabled(enabled)
                .availableProviders(options)
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateOrderIdentityApiConfig(OrderIdentityApiConfigDTO configDTO) {
        if (configDTO == null || configDTO.getProvider() == null) {
            throw new com.example.ht.exception.BusinessException(400, "服务商不能为空");
        }
        String provider = configDTO.getProvider().trim().toUpperCase();
        if (!ORDER_IDENTITY_PROVIDER_LOCAL.equals(provider)) {
            throw new com.example.ht.exception.BusinessException(400, "仅支持免费服务商，收费接口不可配置");
        }
        boolean enabled = configDTO.getEnabled() == null || Boolean.TRUE.equals(configDTO.getEnabled());
        updateOrCreateSystemConfig(
                CONFIG_KEY_ORDER_IDENTITY_PROVIDER,
                provider,
                "订单实名API服务商",
                "订单清关实名校验使用的服务商；仅允许免费通道（LOCAL）",
                CONFIG_GROUP_ORDER_IDENTITY
        );
        updateOrCreateSystemConfig(
                CONFIG_KEY_ORDER_IDENTITY_ENABLED,
                enabled ? "true" : "false",
                "订单实名API开关",
                "关闭后仍要求填写实名信息，但跳过格式外的第三方核验",
                CONFIG_GROUP_ORDER_IDENTITY
        );
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateMiniProgramLaunchConfig(MiniProgramLaunchConfigDTO configDTO) {
        try {
            if (configDTO.getAppId() != null) {
                updateOrCreateSystemConfig(
                        CONFIG_KEY_MINI_PROGRAM_APP_ID,
                        configDTO.getAppId().trim(),
                        "微信小程序AppId",
                        "App 拉起微信小程序时使用的小程序 AppId",
                        CONFIG_GROUP_MINI_PROGRAM_LAUNCH
                );
            }
            if (configDTO.getOriginalId() != null) {
                updateOrCreateSystemConfig(
                        CONFIG_KEY_MINI_PROGRAM_ORIGINAL_ID,
                        configDTO.getOriginalId().trim(),
                        "微信小程序原始ID",
                        "App 拉起微信小程序时使用的小程序原始ID（gh_xxx）",
                        CONFIG_GROUP_MINI_PROGRAM_LAUNCH
                );
            }
            if (configDTO.getPaymentMerchantName() != null) {
                updateOrCreateSystemConfig(
                        CONFIG_KEY_MINI_PROGRAM_PAYMENT_MERCHANT_NAME,
                        configDTO.getPaymentMerchantName().trim(),
                        "支付商户名称",
                        "桥接支付页默认展示的支付商户名称",
                        CONFIG_GROUP_MINI_PROGRAM_LAUNCH
                );
            }
            if (configDTO.getLaunchType() != null) {
                updateOrCreateSystemConfig(
                        CONFIG_KEY_MINI_PROGRAM_LAUNCH_TYPE,
                        String.valueOf(configDTO.getLaunchType()),
                        "小程序拉起版本",
                        "0=正式版，1=开发版，2=体验版",
                        CONFIG_GROUP_MINI_PROGRAM_LAUNCH
                );
            }
            refreshAllConfigCaches();
            return true;
        } catch (Exception e) {
            log.error("更新微信小程序拉起配置失败", e);
            return false;
        }
    }

    @Override
    public MoveTaskQueueConfigVO getMoveTaskQueueConfig() {
        return MoveTaskQueueConfigVO.builder()
                .maxParallelTasks(parseIntConfig(
                        getConfigValueByKey(CONFIG_KEY_MOVE_TASK_QUEUE_MAX_PARALLEL_TASKS),
                        DEFAULT_MOVE_TASK_QUEUE_MAX_PARALLEL_TASKS,
                        1
                ))
                .batchSize(parseIntConfig(
                        getConfigValueByKey(CONFIG_KEY_MOVE_TASK_QUEUE_BATCH_SIZE),
                        DEFAULT_MOVE_TASK_QUEUE_BATCH_SIZE,
                        10
                ))
                .batchSleepMs(parseLongConfig(
                        getConfigValueByKey(CONFIG_KEY_MOVE_TASK_QUEUE_BATCH_SLEEP_MS),
                        DEFAULT_MOVE_TASK_QUEUE_BATCH_SLEEP_MS,
                        0L
                ))
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateMoveTaskQueueConfig(MoveTaskQueueConfigDTO configDTO) {
        try {
            if (configDTO.getMaxParallelTasks() != null) {
                int maxParallelTasks = Math.max(1, configDTO.getMaxParallelTasks());
                updateOrCreateSystemConfig(
                        CONFIG_KEY_MOVE_TASK_QUEUE_MAX_PARALLEL_TASKS,
                        String.valueOf(maxParallelTasks),
                        "搬家队列最大并行任务数",
                        "一键搬家任务允许同时运行的最大任务数，最小为1",
                        CONFIG_GROUP_MOVE_TASK_QUEUE
                );
            }
            if (configDTO.getBatchSize() != null) {
                int batchSize = Math.max(10, configDTO.getBatchSize());
                updateOrCreateSystemConfig(
                        CONFIG_KEY_MOVE_TASK_QUEUE_BATCH_SIZE,
                        String.valueOf(batchSize),
                        "搬家队列批次大小",
                        "一键搬家任务每批处理的商品数量，最小为10",
                        CONFIG_GROUP_MOVE_TASK_QUEUE
                );
            }
            if (configDTO.getBatchSleepMs() != null) {
                long batchSleepMs = Math.max(0L, configDTO.getBatchSleepMs());
                updateOrCreateSystemConfig(
                        CONFIG_KEY_MOVE_TASK_QUEUE_BATCH_SLEEP_MS,
                        String.valueOf(batchSleepMs),
                        "搬家队列批次休眠时长",
                        "一键搬家任务批次之间的休眠时长，单位毫秒，最小为0",
                        CONFIG_GROUP_MOVE_TASK_QUEUE
                );
            }
            refreshAllConfigCaches();
            return true;
        } catch (Exception e) {
            log.error("更新搬家任务队列配置失败", e);
            return false;
        }
    }
    
    // ==================== 会员系统配置相关方法实现 ====================
    
    /**
     * 获取会员系统配置
     *
     * @return 会员系统配置VO
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public ProductFetchConfigVO getProductFetchConfig() {
        return ProductFetchConfigVO.builder()
                .apiBase(getStringConfig(CONFIG_KEY_PRODUCT_FETCH_API_BASE, DEFAULT_PRODUCT_FETCH_API_BASE))
                .newApiBase(getStringConfig(CONFIG_KEY_PRODUCT_FETCH_NEW_API_BASE, DEFAULT_PRODUCT_FETCH_NEW_API_BASE))
                .searchApiBase(getStringConfig(CONFIG_KEY_PRODUCT_FETCH_SEARCH_API_BASE, DEFAULT_PRODUCT_FETCH_SEARCH_API_BASE))
                .tagsApi(getStringConfig(CONFIG_KEY_PRODUCT_FETCH_TAGS_API, DEFAULT_PRODUCT_FETCH_TAGS_API))
                .cookie(getStringConfig(CONFIG_KEY_PRODUCT_FETCH_COOKIE, DEFAULT_PRODUCT_FETCH_COOKIE))
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateProductFetchConfig(ProductFetchConfigDTO configDTO) {
        try {
            if (StringUtils.hasText(configDTO.getApiBase())) {
                updateOrCreateSystemConfig(
                        CONFIG_KEY_PRODUCT_FETCH_API_BASE,
                        configDTO.getApiBase().trim(),
                        "商品抓取列表接口地址",
                        "素材采集商品列表接口基础地址",
                        CONFIG_GROUP_PRODUCT_FETCH
                );
            }
            if (StringUtils.hasText(configDTO.getNewApiBase())) {
                updateOrCreateSystemConfig(
                        CONFIG_KEY_PRODUCT_FETCH_NEW_API_BASE,
                        configDTO.getNewApiBase().trim(),
                        "商品抓取新品接口地址",
                        "素材采集新品列表接口基础地址",
                        CONFIG_GROUP_PRODUCT_FETCH
                );
            }
            if (StringUtils.hasText(configDTO.getTagsApi())) {
                updateOrCreateSystemConfig(
                        CONFIG_KEY_PRODUCT_FETCH_TAGS_API,
                        configDTO.getTagsApi().trim(),
                        "商品抓取标签接口地址",
                        "素材采集标签接口基础地址",
                        CONFIG_GROUP_PRODUCT_FETCH
                );
            }
            if (StringUtils.hasText(configDTO.getSearchApiBase())) {
                updateOrCreateSystemConfig(
                        CONFIG_KEY_PRODUCT_FETCH_SEARCH_API_BASE,
                        configDTO.getSearchApiBase().trim(),
                        "商品搜索接口地址",
                        "素材采集搜索接口基础地址",
                        CONFIG_GROUP_PRODUCT_FETCH
                );
            }
            if (StringUtils.hasText(configDTO.getCookie())) {
                updateOrCreateSystemConfig(
                        CONFIG_KEY_PRODUCT_FETCH_COOKIE,
                        configDTO.getCookie().trim(),
                        "商品抓取Cookie",
                        "素材采集请求使用的Cookie配置",
                        CONFIG_GROUP_PRODUCT_FETCH
                );
            }
            refreshAllConfigCaches();
            return true;
        } catch (Exception e) {
            log.error("更新商品抓取配置失败", e);
            return false;
        }
    }

    // ==================== 平台总站站点信息（浏览器标题 / 图标 / SEO） ====================

    /**
     * 官网配置分组：管理端「系统设置 → 官网配置」页读写的就是 group_data = 3
     * （见 admin-panel/src/views/setting/official-website/index.vue 的 getSystemConfig(3)）。
     */
    private static final int SITE_META_CONFIG_GROUP = 3;
    private static final String CONFIG_KEY_SITE_NAME = "website_name";
    private static final String CONFIG_KEY_SITE_FAVICON = "website_favicon";
    private static final String CONFIG_KEY_SITE_KEYWORDS = "website_keyword";
    private static final String CONFIG_KEY_SITE_DESCRIPTION = "website_describe";
    /**
     * 站点信息本地缓存 TTL：10 秒。
     * 取值兼顾两头——H5 每次启动/每分钟最多打一次库，管理端保存后最迟 10 秒生效，
     * 不会出现"甲方改了刷新页面还是旧标题"的错觉。
     */
    private static final long SITE_META_CACHE_TTL_MS = 10 * 1000L;

    private volatile SiteMetaConfigVO siteMetaCache;
    private volatile long siteMetaCacheAt;

    @Override
    public SiteMetaConfigVO getSiteMetaConfig() {
        SiteMetaConfigVO cached = siteMetaCache;
        if (cached != null && System.currentTimeMillis() - siteMetaCacheAt < SITE_META_CACHE_TTL_MS) {
            return cached;
        }

        // 一次分组查询取全（group=3 只有十几个键），比 4 次 by-key 查询省 3 次往返
        Map<String, String> values = new HashMap<>();
        List<SystemConfig> list = getConfigsByGroup(SITE_META_CONFIG_GROUP);
        if (list != null) {
            for (SystemConfig item : list) {
                if (item == null || item.getConfigKey() == null) {
                    continue;
                }
                values.put(item.getConfigKey(), item.getConfigValue());
            }
        }

        SiteMetaConfigVO config = SiteMetaConfigVO.builder()
                .siteName(trimToEmpty(values.get(CONFIG_KEY_SITE_NAME)))
                .favicon(trimToEmpty(values.get(CONFIG_KEY_SITE_FAVICON)))
                .keywords(trimToEmpty(values.get(CONFIG_KEY_SITE_KEYWORDS)))
                .description(trimToEmpty(values.get(CONFIG_KEY_SITE_DESCRIPTION)))
                .build();

        siteMetaCache = config;
        siteMetaCacheAt = System.currentTimeMillis();
        return config;
    }

    /** null 化空串：前端据此判断"这项没配"，避免把 null 序列化成字符串 "null" 塞进 meta */
    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    // ==================== 店铺商品列表每页条数配置（风格4 列表式） ====================

    @Override
    public ShopListPageSizeConfigVO getShopListPageSizeConfig() {
        ShopListPageSizeConfigVO cached = shopListPageSizeCache;
        if (cached != null
                && System.currentTimeMillis() - shopListPageSizeCacheAt < SHOP_LIST_PAGE_SIZE_CACHE_TTL_MS) {
            return cached;
        }
        ShopListPageSizeConfigVO config = ShopListPageSizeConfigVO.builder()
                .pinnedPageSize(parseShopListPageSize(
                        getConfigValueByKey(CONFIG_KEY_SHOP_LIST_PINNED_PAGE_SIZE),
                        DEFAULT_SHOP_LIST_PINNED_PAGE_SIZE
                ))
                .normalPageSize(parseShopListPageSize(
                        getConfigValueByKey(CONFIG_KEY_SHOP_LIST_NORMAL_PAGE_SIZE),
                        DEFAULT_SHOP_LIST_NORMAL_PAGE_SIZE
                ))
                .build();
        shopListPageSizeCache = config;
        shopListPageSizeCacheAt = System.currentTimeMillis();
        return config;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateShopListPageSizeConfig(ShopListPageSizeConfigDTO configDTO) {
        if (configDTO == null) {
            return false;
        }
        try {
            if (configDTO.getPinnedPageSize() != null) {
                updateOrCreateSystemConfig(
                        CONFIG_KEY_SHOP_LIST_PINNED_PAGE_SIZE,
                        String.valueOf(normalizeShopListPageSize(configDTO.getPinnedPageSize(),
                                DEFAULT_SHOP_LIST_PINNED_PAGE_SIZE)),
                        "店铺列表置顶区每页条数",
                        "店铺商品列表风格4（列表式）置顶区每页显示的商品数量，横向滚动到底时加载下一页",
                        CONFIG_GROUP_SHOP_LIST
                );
            }
            if (configDTO.getNormalPageSize() != null) {
                updateOrCreateSystemConfig(
                        CONFIG_KEY_SHOP_LIST_NORMAL_PAGE_SIZE,
                        String.valueOf(normalizeShopListPageSize(configDTO.getNormalPageSize(),
                                DEFAULT_SHOP_LIST_NORMAL_PAGE_SIZE)),
                        "店铺列表普通区每页条数",
                        "店铺商品列表风格4（列表式）普通区每页显示的商品数量，向下滚动到底时加载下一页",
                        CONFIG_GROUP_SHOP_LIST
                );
            }
            refreshAllConfigCaches();
            return true;
        } catch (Exception e) {
            log.error("更新店铺商品列表每页条数配置失败", e);
            return false;
        }
    }

    /**
     * 解析每页条数配置值：非法（非数字）或越界时收敛到 [1, 100] 区间；配置缺失时返回默认值。
     */
    private int parseShopListPageSize(String value, int defaultValue) {
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }
        try {
            return normalizeShopListPageSize(Integer.parseInt(value.trim()), defaultValue);
        } catch (Exception e) {
            log.warn("店铺列表每页条数配置值无效: {}, 使用默认值: {}", value, defaultValue);
            return defaultValue;
        }
    }

    private int normalizeShopListPageSize(int value, int defaultValue) {
        if (value < MIN_SHOP_LIST_PAGE_SIZE) {
            return MIN_SHOP_LIST_PAGE_SIZE;
        }
        if (value > MAX_SHOP_LIST_PAGE_SIZE) {
            return MAX_SHOP_LIST_PAGE_SIZE;
        }
        return value;
    }

    @Override
    public MembershipSystemConfigVO getMembershipSystemConfig() {
        log.info("获取会员系统配置");
        
        return MembershipSystemConfigVO.builder()
                .agentEnabled(isAgentEnabled())
                .commissionEnabled(isCommissionEnabled())
                .withdrawalReviewEnabled(isWithdrawalReviewEnabled())
                .withdrawalReviewThreshold(getWithdrawalReviewThreshold())
                .build();
    }
    
    /**
     * 更新会员系统配置
     *
     * @param configDTO 会员系统配置DTO
     * @return 是否更新成功
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateMembershipSystemConfig(MembershipSystemConfigDTO configDTO) {
        log.info("更新会员系统配置: {}", configDTO);
        
        try {
            // 更新代理商功能开关
            if (configDTO.getAgentEnabled() != null) {
                updateOrCreateMembershipConfig(
                        CONFIG_KEY_AGENT_ENABLED,
                        String.valueOf(configDTO.getAgentEnabled()),
                        "代理商功能开关",
                        "是否启用代理商功能：true-启用，false-禁用"
                );
            }
            
            // 更新返佣功能开关
            if (configDTO.getCommissionEnabled() != null) {
                updateOrCreateMembershipConfig(
                        CONFIG_KEY_COMMISSION_ENABLED,
                        configDTO.getCommissionEnabled() ? "1" : "0",
                        "返佣功能开关",
                        "是否启用推荐返佣功能：1-启用，0-禁用"
                );
            }
            
            // 更新提现审核开关
            if (configDTO.getWithdrawalReviewEnabled() != null) {
                updateOrCreateMembershipConfig(
                        CONFIG_KEY_WITHDRAWAL_REVIEW_ENABLED,
                        configDTO.getWithdrawalReviewEnabled() ? "1" : "0",
                        "提现审核开关",
                        "是否启用提现审核：1-启用，0-禁用"
                );
            }
            
            // 更新提现审核阈值
            if (configDTO.getWithdrawalReviewThreshold() != null) {
                updateOrCreateMembershipConfig(
                        CONFIG_KEY_WITHDRAWAL_REVIEW_THRESHOLD,
                        configDTO.getWithdrawalReviewThreshold().toPlainString(),
                        "提现审核阈值",
                        "超过此金额的提现需要审核（元）"
                );
            }
            
            refreshAllConfigCaches();
            return true;
        } catch (Exception e) {
            log.error("更新会员系统配置失败", e);
            return false;
        }
    }
    
    /**
     * 检查代理商功能是否启用
     *
     * @return true-启用，false-禁用
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public boolean isAgentEnabled() {
        String value = getConfigValueByKey(CONFIG_KEY_AGENT_ENABLED);
        return "true".equalsIgnoreCase(value);
    }
    
    /**
     * 检查返佣功能是否启用
     *
     * @return true-启用，false-禁用
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public boolean isCommissionEnabled() {
        String value = getConfigValueByKey(CONFIG_KEY_COMMISSION_ENABLED);
        return "1".equals(value) || "true".equalsIgnoreCase(value);
    }
    
    /**
     * 检查提现审核是否启用
     *
     * @return true-启用，false-禁用
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public boolean isWithdrawalReviewEnabled() {
        String value = getConfigValueByKey(CONFIG_KEY_WITHDRAWAL_REVIEW_ENABLED);
        return "1".equals(value) || "true".equalsIgnoreCase(value);
    }
    
    /**
     * 获取提现审核阈值
     *
     * @return 提现审核阈值（元），默认1000.00
     * @author BlackJack
     * @date 2026-01-12
     */
    @Override
    public BigDecimal getWithdrawalReviewThreshold() {
        String value = getConfigValueByKey(CONFIG_KEY_WITHDRAWAL_REVIEW_THRESHOLD);
        if (value == null || value.isEmpty()) {
            return DEFAULT_WITHDRAWAL_THRESHOLD;
        }
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException e) {
            log.warn("提现审核阈值配置值无效: {}, 使用默认值: {}", value, DEFAULT_WITHDRAWAL_THRESHOLD);
            return DEFAULT_WITHDRAWAL_THRESHOLD;
        }
    }
    
    /**
     * 更新或创建会员系统配置项
     *
     * @param key 配置键
     * @param value 配置值
     * @param name 配置名称
     * @param description 配置描述
     * @author BlackJack
     * @date 2026-01-12
     */
    private void updateOrCreateMembershipConfig(String key, String value, String name, String description) {
        updateOrCreateSystemConfig(key, value, name, description, CONFIG_GROUP_MEMBERSHIP);
    }

    private void updateOrCreateSystemConfig(String key, String value, String name, String description, Integer groupData) {
        String existingValue = getConfigValueByKey(key);

        if (existingValue == null) {
            SystemConfig config = new SystemConfig();
            config.setGroupData(groupData);
            config.setName(name);
            config.setConfigKey(key);
            config.setConfigValue(value);
            config.setConfigDesc(description);
            config.setCreateTime(LocalDateTime.now());
            config.setUpdateTime(LocalDateTime.now());
            this.save(config);
            log.info("创建系统配置: key={}, value={}", key, value);
            return;
        }

        LambdaQueryWrapper<SystemConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemConfig::getConfigKey, key);
        SystemConfig config = this.getOne(wrapper);
        if (config != null) {
            config.setConfigValue(value);
            config.setName(name);
            config.setConfigDesc(description);
            config.setGroupData(groupData);
            config.setUpdateTime(LocalDateTime.now());
            this.updateById(config);
            log.info("更新系统配置: key={}, value={}", key, value);
        }
    }

    private Integer parseLaunchType(String value) {
        try {
            int launchType = Integer.parseInt(value);
            return launchType >= 0 && launchType <= 2 ? launchType : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private String getStringConfig(String key, String defaultValue) {
        String value = getConfigValueByKey(key);
        return StringUtils.hasText(value) ? value : defaultValue;
    }

    private int parseIntConfig(String value, int defaultValue, int minValue) {
        try {
            return Math.max(minValue, Integer.parseInt(value));
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private long parseLongConfig(String value, long defaultValue, long minValue) {
        try {
            return Math.max(minValue, Long.parseLong(value));
        } catch (Exception e) {
            return defaultValue;
        }
    }

    /**
     * 刷新所有依赖system_config的缓存
     */
    private void refreshAllConfigCaches() {
        try {
            platformPaymentConfigCache.refreshConfig();
            // 任一系统配置写操作都会走到这里，顺带失效「每页条数」的进程内缓存
            shopListPageSizeCache = null;
            shopListPageSizeCacheAt = 0L;
            log.debug("系统配置变更，已刷新所有配置缓存");
        } catch (Exception e) {
            log.warn("刷新配置缓存失败", e);
        }
    }

    // ==================== 统一域名配置方法实现 ====================

    @Override
    public String getBaseDomain() {
        if (StringUtils.hasText(baseDomainOverride)) {
            return baseDomainOverride.replaceAll("/+$", "");
        }
        String baseDomain = getConfigValueByKey(CONFIG_KEY_BASE_DOMAIN);
        if (baseDomain == null || baseDomain.isEmpty()) {
            log.warn("base_domain 未配置，返回空");
            return "";
        }
        // 去除尾部斜杠
        if (baseDomain.endsWith("/")) {
            baseDomain = baseDomain.substring(0, baseDomain.length() - 1);
        }
        return baseDomain;
    }

    @Override
    public String getFileBaseUrl() {
        if (StringUtils.hasText(fileBaseUrlOverride)) {
            return fileBaseUrlOverride.trim().replaceAll("/+$", "");
        }
        return getBaseDomain() + "/api/files";
    }

    @Override
    public String getFileBaseUrl(String baseDomain) {
        if (StringUtils.hasText(fileBaseUrlOverride)) {
            return fileBaseUrlOverride.trim().replaceAll("/+$", "");
        }
        return baseDomain + "/api/files";
    }

    @Override
    public String getApiBaseUrl() {
        return getBaseDomain() + "/api";
    }

    @Override
    public String getApiBaseUrl(String baseDomain) {
        return baseDomain + "/api";
    }
}
