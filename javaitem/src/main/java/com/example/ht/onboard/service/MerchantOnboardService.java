package com.example.ht.onboard.service;

import com.alibaba.fastjson.JSONObject;
import com.example.ht.common.Result;
import com.example.ht.dto.merchant.EnterpriseMerchantRequest;
import com.example.ht.dto.merchant.IndividualMerchantRequest;
import com.example.ht.dto.merchant.MerchantModifyRequest;
import com.example.ht.dto.merchant.PersonalMerchantRequest;
import com.example.ht.onboard.dto.*;
import com.example.ht.onboard.entity.MerchantOnboard;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

public interface MerchantOnboardService {
    String apply(OnboardApplyDTO dto);

    OnboardStatusDTO status(Long userId);

    OnboardDetailDTO detail(String applyNo);

    String resubmit(OnboardResubmitDTO dto);

    String applyEnterprise(EnterpriseMerchantRequest dto, Long userId);

    String applyIndividual(IndividualMerchantRequest dto, Long userId);

    String applyPersonal(PersonalMerchantRequest dto, Long userId);

    String merchantUploadFile(MultipartFile file, String fileType);

    MerchantOnboard getMerchant(String type);

    Result<String> notifyBasicdata(JSONObject requestObj);

    /**
     * 进件审核回调处理
     * @param requestObj 回调数据
     * @return 处理结果
     */
    Result<String> handleBasicdataNotify(JSONObject requestObj);

    /**
     * 业务开通审核回调处理
     * @param requestObj 回调数据
     * @return 处理结果
     */
    Result<String> handleBusiAuditNotify(JSONObject requestObj);

    /**
     * 业务开通结果回调处理（微信/支付宝/银联等渠道开通结果）
     * @param requestObj 回调数据
     * @return 处理结果
     */
    Result<String> handleBusiResultNotify(JSONObject requestObj);

    /**
     * 电子协议签署回调处理
     * @param requestObj 回调数据
     * @return 处理结果
     */
    Result<String> handleAgreementNotify(JSONObject requestObj);

    /**
     * 微信商户配置回调处理
     * @param requestObj 回调数据
     * @return 处理结果
     */
    Result<String> handleWxConfigNotify(JSONObject requestObj);

    /**
     * 汇付统一回调处理
     * @param requestObj 回调数据
     * @return 处理结果
     */
    Result<String> handleHuifuNotify(JSONObject requestObj);

    Result<String> openMerchantBusi(Long userId, List<String> busiTypes);

    Result<String> openMerchantBusi(Long userId, String huifuId, List<String> busiTypes);

    Result<String> openMerchantBusi(Long userId, String huifuId, String enableWx, String enableAli, String enableUnion, String enableBank);

    /**
     * 查询申请单审核状态（调用汇付接口）
     * @param type 商户类型: PERSONAL/INDIVIDUAL/ENTERPRISE
     * @return 查询结果
     */
    Result<Map<String, Object>> queryApplyStatus(String type);

    /**
     * 微信实名认证
     * @param huifuId 汇付客户ID
     * @return 结果
     */
    Result<String> wxRealNameAuth(String huifuId);

    /**
     * 微信商户配置
     * 配置微信公众号和小程序支付的APPID和授权目录
     * @param userId 当前用户ID
     * @param huifuId 汇付客户ID（可选，不传则取最新商户）
     * @param feeType 业务开通类型：01-公众号，02-小程序，03-公众号+小程序
     * @param wxAppletAppId 小程序APPID（可选，不传则使用渠道商配置）
     * @return 结果
     */
    Result<String> wxMerchantConfig(Long userId, String huifuId, String feeType, String wxAppletAppId);

    /**
     * 手动重试微信商户绑定
     * @param merchantType 商户类型: PERSONAL/INDIVIDUAL/ENTERPRISE
     * @return 结果
     */
    Result<String> retryWxMerchantConfig(String merchantType);

    /**
     * 获取用户端商户状态（整合所有状态信息）
     * @param type 商户类型: PERSONAL/INDIVIDUAL/ENTERPRISE
     * @return 用户端状态信息
     */
    MerchantStatusForUserDTO getUserStatus(String type);

    /**
     * 获取用户所有类型的商户状态
     * @return Map: key为商户类型(PERSONAL/INDIVIDUAL/ENTERPRISE)，value为状态信息，无记录则value为null
     */
    Map<String, MerchantStatusForUserDTO> getUserStatusAll();

    /**
     * 查询商户详细信息并同步到数据库
     * 1. 调用汇付API查询商户详细信息
     * 2. 对比数据库，如果渠道状态不一致则更新
     * 3. 同步子商户号、协议状态、商户状态等
     * 4. 最后调用微信实名状态查询
     *
     * @param huifuId 汇付客户ID
     * @return 汇付API返回的原始数据
     */
    Result<Map<String, Object>> queryAndSyncMerchantBasicdata(String huifuId);

    /**
     * 查询微信实名认证状态并同步到数据库
     * 同步微信实名认证状态码、二维码、拒绝原因与 wx_authorize_stat。
     * 其中：
     * - wx_authorize_stat=1 表示微信实名认证成功
     * - wx_status=Y 表示微信支付开通成功
     * - 当本次同步已落库且满足条件时，需要在当前同步链路内立即触发微信商户绑定配置
     *
     * @param huifuId 汇付客户ID
     * @return 汇付API返回的原始数据
     */
    Result<Map<String, Object>> queryAndSyncWxRealNameAuthStatus(String huifuId);

    /**
     * 支付宝实名认证
     * @param huifuId 汇付客户ID
     * @return 结果
     */
    Result<String> aliRealNameAuth(String huifuId);

    /**
     * 查询支付宝实名认证状态并同步到数据库
     * @param huifuId 汇付客户ID
     * @return 汇付API返回的原始数据
     */
    Result<Map<String, Object>> queryAndSyncAliRealNameAuthStatus(String huifuId);

    /**
     * 商户基本信息修改
     * 用于处理进件被驳回或需要补件的情况
     *
     * @param request 完整的进件请求数据（和新增时一样）
     * @param type 商户类型: PERSONAL/INDIVIDUAL/ENTERPRISE
     * @return 处理结果
     */
    Result<String> modifyMerchant(EnterpriseMerchantRequest request, String type);

    /**
     * 重新上传图片并重试微信实名认证
     * @param request 重试请求（包含新的图片URL）
     * @return 处理结果
     */
    Result<String> retryWxRealNameAuth(WxRealnameRetryRequest request);

}
