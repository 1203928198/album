package com.example.ht.service;

import com.example.ht.common.PageResult;
import com.example.ht.dto.AdminMerchantDTO;
import com.example.ht.dto.AdminMerchantProfileUpdateDTO;
import com.example.ht.dto.AdminMerchantQueryDTO;
import com.example.ht.dto.AdminMerchantUpdateDTO;

import java.util.Map;

/**
 * 管理后台商家管理Service接口
 * 
 * @author ht
 * @since 2024-01-01
 */
public interface AdminMerchantService {

    /**
     * 分页查询商家列表
     * 
     * @param queryDTO 查询条件
     * @return 商家列表
     */
    PageResult<AdminMerchantDTO> getMerchantList(AdminMerchantQueryDTO queryDTO);

    /**
     * 根据ID查询商家详情
     * 
     * @param merchantId 商家ID
     * @return 商家详情
     */
    AdminMerchantDTO getMerchantDetail(Long merchantId);

    /**
     * 审核商家进件
     * 
     * @param updateDTO 更新信息
     * @return 是否成功
     */
    boolean reviewMerchant(AdminMerchantUpdateDTO updateDTO);

    /**
     * 编辑商家资料（管理后台「编辑」对话框 + 「启用/禁用」对话框的统一落库口）
     *
     * <p>merchantId 是进件ID（merchant_onboard.id，与列表返回的 id 同源），
     * 内部解析出 sys_user.id 后更新用户资料（手机号/邮箱/头像/昵称/状态），
     * 并按需更新绑定店铺（shop_info.shop_name/shop_logo）与进件地址。</p>
     *
     * @param merchantId 进件ID
     * @param updateDTO  可落库字段见 {@link com.example.ht.dto.AdminMerchantProfileUpdateDTO}
     * @return 是否成功
     */
    boolean updateMerchantProfile(Long merchantId, AdminMerchantProfileUpdateDTO updateDTO);

    /**
     * 删除商家（逻辑删除，口径与 AdminUserServiceImpl#deleteUser 一致）
     *
     * <p>不物理删除任何表：绑定用户走 sys_user.deleted=1（@TableLogic）并清空
     * openid/unionid/phone/email；进件记录标记 status=deleted，
     * 列表查询（getMerchantList）排除该状态。</p>
     *
     * @param merchantId 进件ID
     * @return 是否成功
     */
    boolean deleteMerchant(Long merchantId);

    /**
     * 获取商家统计信息
     * 
     * @return 统计信息
     */
    Map<String, Object> getMerchantStatistics();

    /**
     * 获取商家状态统计
     * 
     * @return 状态统计
     */
    Map<String, Object> getMerchantStatusStatistics();

    /**
     * 获取商家进件趋势
     * 
     * @param days 天数
     * @return 趋势数据
     */
    Map<String, Object> getMerchantOnboardTrend(int days);
}