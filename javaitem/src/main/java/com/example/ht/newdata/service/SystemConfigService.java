package com.example.ht.newdata.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.newdata.entity.SystemConfig;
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

import java.util.List;
import java.util.Map;

/**
 * 系统配置表Service接口
 * 
 * @update BlackJack 2026-01-12 添加会员系统配置相关方法
 */
public interface SystemConfigService extends IService<SystemConfig> {

    /**
     * 分页查询系统配置列表
     * @param page 页码
     * @param pageSize 每页数量
     * @param group 分组（可选）
     * @return 分页结果
     */
    PageResult<SystemConfig> getSystemConfigList(Integer page, Integer pageSize, Integer group);

    /**
     * 根据配置键获取配置值
     * @param configKey 配置键
     * @return 配置值
     */
    String getConfigValueByKey(String configKey);

    /**
     * 根据分组获取配置列表
     * @param group 分组
     * @return 配置列表
     */
    List<SystemConfig> getConfigsByGroup(Integer group);

    /**
     * 添加系统配置
     * @param systemConfig 系统配置信息
     * @return 是否成功
     */
    boolean addSystemConfig(SystemConfig systemConfig);
    /**
     * 批量添加系统配置
     * @param systemConfigs 系统配置列表
     * @return 是否成功
     */
    boolean addSystemConfigBatch(List<SystemConfig> systemConfigs);
    /**
     * 批量更新系统配置
     * @param systemConfigs 系统配置列表
     * @return 是否成功
     */
    boolean updateSystemConfigBatch(List<SystemConfig> systemConfigs);

    /**
     * 更新系统配置
     * @param systemConfig 系统配置信息
     * @return 是否成功
     */
    boolean updateSystemConfig(SystemConfig systemConfig);

    /**
     * 删除系统配置
     * @param id 配置ID
     * @return 是否成功
     */
    boolean deleteSystemConfig(Long id);

    /**
     * 获取所有配置的键值对
     * @return 配置键值对Map
     */
    Map<String, String> getAllConfigMap();

    /**
     * 获取微信小程序拉起配置
     */
    MiniProgramLaunchConfigVO getMiniProgramLaunchConfig();

    /**
     * 更新微信小程序拉起配置
     */
    boolean updateMiniProgramLaunchConfig(MiniProgramLaunchConfigDTO configDTO);

    /**
     * 获取商家收款码配置（公众号 AppId + 支付回调域名）
     * <p>供 C 端/商家端读取，不含敏感密钥。
     */
    PaymentCodeConfigVO getPaymentCodeConfig();

    /**
     * 获取订单清关实名 API 配置（仅免费服务商）
     */
    OrderIdentityApiConfigVO getOrderIdentityApiConfig();

    /**
     * 更新订单清关实名 API 配置（拒绝收费服务商）
     */
    boolean updateOrderIdentityApiConfig(OrderIdentityApiConfigDTO configDTO);

    /**
     * 获取搬家任务队列配置
     */
    MoveTaskQueueConfigVO getMoveTaskQueueConfig();

    /**
     * 更新搬家任务队列配置
     */
    boolean updateMoveTaskQueueConfig(MoveTaskQueueConfigDTO configDTO);

    ProductFetchConfigVO getProductFetchConfig();

    boolean updateProductFetchConfig(ProductFetchConfigDTO configDTO);

    // ==================== 店铺商品列表每页条数配置（风格4 列表式） ====================

    /**
     * 获取平台总站（聚合平台）站点信息
     *
     * <p>读管理端「系统设置 → 官网配置」写入的 4 个键（system_config.group_data = 3）：
     * website_name / website_favicon / website_keyword / website_describe。
     * 仅供平台总站（my-shop H5）经 {@code GET /public/site-meta} 匿名读取；
     * 外链店铺不读这份配置，继续用各自店铺的链接标题/图标/关键词/描述。
     *
     * @return 站点信息VO（未配置项为空串，不返回 null）
     */
    SiteMetaConfigVO getSiteMetaConfig();

    /**
     * 获取店铺商品列表（风格4 列表式）每页显示条数配置
     *
     * <p>C 端经 {@code GET /config/shop-list-page-size} 读取；配置缺失或非法时回退默认值，
     * 保证 C 端永远拿到可用的正整数。
     *
     * @return 每页条数配置VO（pinnedPageSize 置顶列表、normalPageSize 普通列表）
     */
    ShopListPageSizeConfigVO getShopListPageSizeConfig();

    /**
     * 更新店铺商品列表（风格4 列表式）每页显示条数配置
     *
     * <p>字段为 null 表示本次不修改该项；数值越界会收敛到允许范围 [1, 100]。
     *
     * @param configDTO 每页条数配置DTO
     * @return 是否更新成功
     */
    boolean updateShopListPageSizeConfig(ShopListPageSizeConfigDTO configDTO);
    
    // ==================== 会员系统配置相关方法 ====================
    
    /**
     * 获取会员系统配置
     * 包含：代理商功能开关、返佣功能开关、提现审核开关、提现审核阈值
     *
     * @return 会员系统配置VO
     * @author BlackJack
     * @date 2026-01-12
     */
    MembershipSystemConfigVO getMembershipSystemConfig();
    
    /**
     * 更新会员系统配置
     * 支持配置项：agent_enabled, commission_enabled, withdrawal_review_enabled, withdrawal_review_threshold
     *
     * @param configDTO 会员系统配置DTO
     * @return 是否更新成功
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean updateMembershipSystemConfig(MembershipSystemConfigDTO configDTO);
    
    /**
     * 检查代理商功能是否启用
     *
     * @return true-启用，false-禁用
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean isAgentEnabled();
    
    /**
     * 检查返佣功能是否启用
     *
     * @return true-启用，false-禁用
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean isCommissionEnabled();
    
    /**
     * 检查提现审核是否启用
     *
     * @return true-启用，false-禁用
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean isWithdrawalReviewEnabled();
    
    /**
     * 获取提现审核阈值
     *
     * @return 提现审核阈值（元），默认1000.00
     * @author BlackJack
     * @date 2026-01-12
     */
    java.math.BigDecimal getWithdrawalReviewThreshold();

    // ==================== 统一域名配置方法 ====================

    /**
     * 获取系统基础域名
     * 从 system_config 表读取 base_domain 配置
     *
     * @return 基础域名，如 https://123.wwyxc.cn（不带尾部斜杠）
     */
    String getBaseDomain();

    /**
     * 获取文件访问基础URL
     *
     * @return baseDomain + "/api/files"，如 https://123.wwyxc.cn/api/files
     */
    String getFileBaseUrl();
    
    /**
     * 获取文件访问基础URL
     *
     * @return baseDomain + "/api/files"，如 https://123.wwyxc.cn/api/files
     */
    String getFileBaseUrl(String baseDomain);


    /**
     * 获取API基础URL
     *
     * @return baseDomain + "/api"，如 https://123.wwyxc.cn/api
     */
    String getApiBaseUrl();
    
    /**
     * 获取API基础URL
     *
     * @return baseDomain + "/api"，如 https://123.wwyxc.cn/api
     */
    String getApiBaseUrl(String baseDomain);
}
