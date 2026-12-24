package com.example.ht.imagesearch.service;

import com.example.ht.imagesearch.dto.SyncBoostGrantDTO;
import com.example.ht.imagesearch.dto.SyncBoostPackageDTO;
import com.example.ht.payment.dto.VirtualPayResponseDto;

import java.util.List;

/**
 * 同步加速套餐用户端购买服务（需求10.1 用户自助购买加速套餐）
 *
 * <p>下单/虚拟支付/支付成功开通链路参照 storage 模块存储套餐购买实现；
 * 支付成功后复用 {@link SyncBoostPackageService#grant}（内含续期叠加到期时间与
 * Python 优先队列同步），本服务不重复调用 Python。</p>
 */
public interface SyncBoostUserService {

    /**
     * 用户端：获取启用的加速套餐列表（价格已由分转元）
     */
    List<SyncBoostPackageDTO> listEnabledPackages();

    /**
     * 用户端：获取当前用户生效中的加速权益（grant 记录/到期时间/级别/剩余天数）
     *
     * @return 无生效中权益时返回 null
     */
    SyncBoostGrantDTO getActiveGrant(Long userId);

    /**
     * 用户端：微信虚拟支付购买同步加速套餐（小程序端）
     * 创建业务订单 + 支付订单（PENDING），返回调起微信虚拟支付所需参数，支付成功后由
     * {@link com.example.ht.imagesearch.handler.SyncBoostPaymentSuccessHandler} 开通加速。
     *
     * @param userId    用户ID
     * @param packageId 套餐ID
     * @param wxCode    微信登录凭证（code），用于换取 session_key 计算用户态签名
     * @param userIp    客户端IP
     * @return 支付响应（包含调起微信虚拟支付所需参数）
     */
    VirtualPayResponseDto purchaseByWechatVirtualPay(Long userId, Long packageId, String wxCode,
                                                     String userIp) throws Exception;
}
