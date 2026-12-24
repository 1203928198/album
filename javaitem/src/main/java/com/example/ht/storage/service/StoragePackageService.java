package com.example.ht.storage.service;

import com.example.ht.payment.dto.PaymentResponseDTO;
import com.example.ht.payment.dto.VirtualPayResponseDto;
import com.example.ht.storage.dto.StoragePackageCreateDTO;
import com.example.ht.storage.dto.StoragePackageDTO;
import com.example.ht.storage.dto.UserStoragePurchaseDTO;

import javax.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 存储套餐服务
 */
public interface StoragePackageService {

    /**
     * 用户端：获取启用的套餐列表
     */
    List<StoragePackageDTO> getAvailablePackages();

    /**
     * 用户端：购买存储套餐（创建订单 + 调起微信支付）
     */
    PaymentResponseDTO purchasePackage(Long userId, Long packageId, String wxCode, HttpServletRequest request);

    /**
     * 管理后台：获取所有套餐列表
     */
    List<StoragePackageDTO> getAllPackages();

    /**
     * 管理后台：创建套餐
     */
    void createPackage(StoragePackageCreateDTO dto);

    /**
     * 管理后台：编辑套餐
     */
    void updatePackage(StoragePackageCreateDTO dto);

    /**
     * 管理后台：删除套餐
     */
    void deletePackage(Long id);

    /**
     * 用户端：获取用户的存储购买记录列表
     */
    List<UserStoragePurchaseDTO> getUserPurchaseList(Long userId);

    /**
     * 微信虚拟支付购买存储套餐（小程序端）
     * 创建支付订单，支付成功后自动开通存储套餐
     *
     * @param userId 用户ID
     * @param packageId 套餐ID
     * @param code 微信登录凭证（code）
     * @param userIp 用户IP地址
     * @return 支付响应（包含调起微信支付所需参数）
     */
    VirtualPayResponseDto purchaseByWechatVirtualPay(Long userId, Long packageId, String code, String userIp) throws Exception;


}
