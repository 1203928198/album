package com.example.ht.onboard.service.impl;

import cn.hutool.core.date.DateUnit;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.json.JSONUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.common.ErrorCode;
import com.example.ht.common.Result;
import com.example.ht.config.LocalFileConfig;
import com.example.ht.config.MerConfiguration;
import com.example.ht.config.WxConfig;
import com.example.ht.entity.BankCard;
import com.example.ht.mapper.BankCardMapper;
import com.example.ht.payment.entity.PaymentChannelConfig;
import com.example.ht.payment.mapper.PaymentChannelConfigMapper;
import com.example.ht.payment.service.PaymentChannelConfigService;
import com.example.ht.dto.merchant.EnterpriseMerchantRequest;
import com.example.ht.dto.merchant.IndividualMerchantRequest;
import com.example.ht.dto.merchant.MerchantModifyRequest;
import com.example.ht.dto.merchant.PersonalMerchantRequest;
import com.example.ht.util.MerUtil;
import com.example.ht.exception.BusinessException;
import com.example.ht.onboard.constant.MerchantOnboardWxConfigConstants;
import com.example.ht.onboard.dto.*;
import com.example.ht.onboard.entity.MerchantAccount;
import com.example.ht.onboard.entity.MerchantOnboard;
import com.example.ht.onboard.entity.MerchantOnboardDetail;
import com.example.ht.onboard.entity.MerchantOnboardLog;
import com.example.ht.onboard.mapper.MerchantAccountMapper;
import com.example.ht.onboard.mapper.MerchantOnboardDetailMapper;
import com.example.ht.onboard.mapper.MerchantOnboardLogMapper;
import com.example.ht.onboard.mapper.MerchantOnboardMapper;
import com.example.ht.onboard.service.MerchantOnboardService;
import com.example.ht.onboard.service.MerchantOnboardStateMachineService;
import com.example.ht.onboard.service.OnboardFieldValidationService;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.util.FileUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.PostConstruct;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.awt.image.BufferedImage;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

// 微信商户绑定最大重试次数：与 WxRealnameStatusSyncTask 共用同一常量来源
import static com.example.ht.onboard.constant.MerchantOnboardWxConfigConstants.WX_CONFIG_MAX_RETRY_COUNT;

@Slf4j
@org.springframework.context.annotation.Primary
@Service
@RequiredArgsConstructor
public class MerchantOnboardServiceImpl implements MerchantOnboardService {

    private static final long WX_REALNAME_QUERY_INTERVAL_SECONDS = 300L;
    // 微信商户绑定最大重试次数统一取自 MerchantOnboardWxConfigConstants（静态导入），
    // 与 WxRealnameStatusSyncTask 共用同一常量，避免历史上 2/3 不一致导致“跑满写终态”分支不可达。

    private final MerchantOnboardMapper onboardMapper;
    private final MerchantOnboardDetailMapper detailMapper;
    private final MerchantAccountMapper accountMapper;
    private final MerchantOnboardLogMapper onboardLogMapper;
    private final MerchantOnboardStateMachineService stateMachineService;
    private final OnboardFieldValidationService fieldValidationService;
    private final MerConfiguration merConfiguration;
    private final LocalFileConfig localFileConfig;
    private final WxConfig wxConfig;
    private final PaymentChannelConfigMapper channelConfigMapper;
    private final BankCardMapper bankCardMapper;
    /**
     * 支付渠道配置服务（从数据库读取汇付配置）
     * @author Claude
     * @since 2026-01-31
     */
    private final PaymentChannelConfigService paymentChannelConfigService;
    private final com.example.ht.newdata.service.SystemConfigService systemConfigService;

    @Autowired
    @Qualifier("onboardAsyncExecutor")
    private Executor asyncExecutor;

    /** busiResult 回调去重（key=req_seq_id + notify_type, value=处理时间戳），TTL 10分钟 */
    private final ConcurrentHashMap<String, Long> busiResultProcessedMap = new ConcurrentHashMap<>();
    private static final long BUSI_RESULT_DEDUP_TTL_MS = 10 * 60 * 1000L;

    @Transactional(rollbackFor = Exception.class)
    @Override
    public String apply(OnboardApplyDTO dto) {
        // 1. 字段校验
        OnboardFieldValidationService.FieldValidationResult validationResult = fieldValidationService.validateOnboardApply(dto);

        if (!validationResult.isValid()) {
            // 将校验错误转换为业务异常
            StringBuilder errorMsg = new StringBuilder("进件资料校验失败：");
            for (OnboardFieldValidationService.FieldValidationError error : validationResult.getErrors()) {
                errorMsg.append(error.getErrorMessage()).append("; ");
            }
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), errorMsg.toString());
        }

        // 2. 基础校验
        if (dto.getMerchantName() == null || dto.getMerchantType() == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST.code(), "商户名称/主体类型必填");
        }
        String applyNo = "ONB" + IdUtil.getSnowflakeNextIdStr();
        MerchantOnboard entity = new MerchantOnboard();
        entity.setApplyNo(applyNo);
        entity.setUserId(dto.getUserId());
        entity.setMerchantType(dto.getMerchantType());
        entity.setMerchantName(dto.getMerchantName());
        entity.setShortName(dto.getShortName());
        entity.setMcc(dto.getMcc());
        entity.setProvince(dto.getProvince());
        entity.setCity(dto.getCity());
        entity.setDistrict(dto.getDistrict());
        entity.setAddress(dto.getAddress());
        // 使用状态机初始化状态
        entity.setStatus(MerchantOnboardStateMachineService.STATUS_SUBMITTED);
        entity.setChannelMask(0);
        entity.setCreateTime(new Date());
        entity.setUpdateTime(new Date());

        // 设置商户号（预生成）
        entity.setMerchantNo("M" + IdUtil.getSnowflakeNextIdStr());

        // 存档明细
        MerchantOnboardDetail detail = new MerchantOnboardDetail();
        detail.setApplyNo(applyNo);
        detail.setVersion(1);
        detail.setPayloadJson(dto.getPayloadJson());
        detail.setCreateTime(new Date());

        // 调用汇付接口
        Result<String> result;

        // 根据商户类型选择不同的进件接口
        long startTime = System.currentTimeMillis();
        if ("ENTERPRISE".equals(dto.getMerchantType())) {
            EnterpriseMerchantRequest enterpriseReq = JSONUtil.toBean(dto.getPayloadJson(), EnterpriseMerchantRequest.class);
            result = MerUtil.merchantBasicdataEnt(enterpriseReq);
        } else if ("INDIVIDUAL".equals(dto.getMerchantType())) {
            // 个体户也使用企业进件接口
            EnterpriseMerchantRequest enterpriseReq = JSONUtil.toBean(dto.getPayloadJson(), EnterpriseMerchantRequest.class);
            result = MerUtil.merchantBasicdataEnt(enterpriseReq);
        } else {
            throw new RuntimeException("不支持的商户类型: " + dto.getMerchantType());
        }
        logApiRequest("merchantBasicdataEnt", applyNo, null, dto.getUserId(),
                dto.getPayloadJson(), result, startTime);

        // 处理汇付接口返回结果
        if (result.getCode() != 200) {
            throw new RuntimeException("汇付接口调用失败: " + result.getMessage());
        }

        detail.setResultJson(result.getData());
        JSONObject object = JSONObject.parseObject(result.getData());
        entity.setHuifuId(object.getString("huifu_id"));

        // 保存到数据库
        onboardMapper.insert(entity);
        detailMapper.insert(detail);

        log.info("onboard apply created with huifuId={}, applyNo={}", entity.getHuifuId(), applyNo);
        return applyNo;
    }

//    @PostConstruct
//    public void init() {
//        openMerchantBusi("ONB2013222216793075712", null);
//    }

    /**
     * 商户业务开通处理
     * @param userId 用户ID
     * @param busiTypes 要开通的业务类型列表（可选，为空则开通默认业务）
     * @return 业务开通结果
     */
    @Transactional(rollbackFor = Exception.class)
    public Result<String> openMerchantBusi(Long userId, List<String> busiTypes) {
        return openMerchantBusi(userId, null, busiTypes);
    }

    /**
     * 商户业务开通处理（支持huifuId精确查询）
     * @param userId 用户ID
     * @param huifuId 汇付ID（用于精确查询商户，为空时按userId+创建时间取最新）
     * @param busiTypes 要开通的业务类型列表（可选，为空则开通默认业务）
     * @return 业务开通结果
     */
    @Transactional(rollbackFor = Exception.class)
    public Result<String> openMerchantBusi(Long userId, String huifuId, List<String> busiTypes) {
        // 从配置读取支持的支付方式
        String supportedPayments = paymentChannelConfigService.getSupportedPayments();
        Set<String> payments = new HashSet<>(Arrays.asList(supportedPayments.split(",")));
        String enableWx = payments.contains("wechat") ? "Y" : "N";
        String enableAli = payments.contains("alipay") ? "Y" : "N";
        String enableUnion = payments.contains("unionpay") ? "Y" : "N";
        String enableBank = payments.contains("bankcard") ? "Y" : "N";
        return openMerchantBusi(userId, huifuId, enableWx, enableAli, enableUnion, enableBank);
    }

    /**
     * 商户业务开通处理（支持渠道选择）
     * @param userId 用户ID
     * @param huifuId 汇付ID（用于精确查询商户，为空时按userId+创建时间取最新）
     * @param enableWx 是否开通微信（Y/N）
     * @param enableAli 是否开通支付宝（Y/N）
     * @param enableUnion 是否开通银联二维码（Y/N）
     * @param enableBank 是否开通银行卡（Y/N）
     * @return 业务开通结果
     */
    @Transactional(rollbackFor = Exception.class)
    public Result<String> openMerchantBusi(Long userId, String huifuId, String enableWx, String enableAli, String enableUnion, String enableBank) {
        // 1. 查询进件信息
        MerchantOnboard merchantOnboard;
        if (StrUtil.isNotBlank(huifuId)) {
            // 有huifuId直接用huifuId查询
            merchantOnboard = onboardMapper.selectOne(
                new LambdaQueryWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getHuifuId, huifuId)
            );
        } else {
            // 没有huifuId用userId查询，按创建时间倒序取最新
            merchantOnboard = onboardMapper.selectOne(
                new LambdaQueryWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getUserId, userId)
                    .orderByDesc(MerchantOnboard::getCreateTime)
                    .last("limit 1")
            );
        }
        if (merchantOnboard == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.code(), "未找到进件申请");
        }

        // 本地申请单号（用于查询detail表）
        String localApplyNo = merchantOnboard.getApplyNo();

        // 检查状态，只有审核通过的商户才能开通业务
        if (!MerchantOnboardStateMachineService.STATUS_APPROVED.equals(merchantOnboard.getStatus())) {
            return Result.error("商户进件未审核通过，无法开通业务");
        }

        // 不再检查数据库状态，直接调用API，根据API返回结果决定下一步
        // 如果API返回已开通，会在响应中体现

        // 2. 获取进件详情（从payload中提取签约人信息，从resultJson中提取汇付apply_no）
        MerchantOnboardDetail detail = detailMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboardDetail>()
                .eq(MerchantOnboardDetail::getApplyNo, localApplyNo)
                .orderByDesc(MerchantOnboardDetail::getVersion)
                .last("limit 1")
        );

        JSONObject payload = null;
        // TODO-REVERT: 优先从数据库huifu_apply_no字段获取（个人商户API不返回apply_no，已在保存时用reqSeqId替代）
        String applyNo = merchantOnboard.getHuifuApplyNo();
        if (detail != null) {
            if (StrUtil.isNotBlank(detail.getPayloadJson())) {
                payload = JSONObject.parseObject(detail.getPayloadJson());
            }
            // 如果数据库字段为空，尝试从result_json中获取（兼容老数据）
            if (StrUtil.isBlank(applyNo) && StrUtil.isNotBlank(detail.getResultJson())) {
                JSONObject resultJson = JSONObject.parseObject(detail.getResultJson());
                applyNo = resultJson.getString("apply_no");
            }
        }

        if (StrUtil.isBlank(applyNo)) {
            return Result.error("未找到汇付申请单号");
        }

        // 3. 构建商户业务开通请求
        MerchantBusiOpenRequest busiOpenRequest = buildBusiOpenRequest(merchantOnboard, payload, applyNo, enableWx, enableAli, enableUnion, enableBank);

        // 打印完整的请求参数
        log.info("商户业务开通请求参数: {}", JSON.toJSONString(busiOpenRequest));

        // 4. 调用MerUtil工具类的商户业务开通方法
        long startTime = System.currentTimeMillis();
        Result<String> result = MerUtil.merchantBusiOpen(busiOpenRequest);
        logApiRequest("merchantBusiOpen", localApplyNo, merchantOnboard.getHuifuId(), merchantOnboard.getUserId(),
                JSON.toJSONString(busiOpenRequest), result, startTime);

        // 5. 更新业务开通状态
        if (result.getCode() != 200) {
            merchantOnboard.setBusiOpenStatus("FAILED");
            merchantOnboard.setBusiOpenError(result.getMessage());
            onboardMapper.updateById(merchantOnboard);
            log.error("商户业务开通失败: localApplyNo={}, applyNo={}, error={}", localApplyNo, applyNo, result.getMessage());
            return result;
        }

        // 业务开通成功提交
        merchantOnboard.setBusiOpenStatus("PROCESSING");  // 设为处理中，等待异步回调确认
        // 解析同步返回的 apply_no 保存到 busiApplyNo
        String respCode = null;
        if (StrUtil.isNotBlank(result.getData())) {
            try {
                JSONObject respData = JSONObject.parseObject(result.getData());
                String busiApplyNo = respData.getString("apply_no");
                if (StrUtil.isNotBlank(busiApplyNo)) {
                    merchantOnboard.setBusiApplyNo(busiApplyNo);
                }
                respCode = respData.getString("resp_code");
            } catch (Exception e) {
                log.warn("解析业务开通响应失败: {}", result.getData());
            }
        }
        merchantOnboard.setUpdateTime(new Date());
        onboardMapper.updateById(merchantOnboard);

        // 如果返回审核中(90000000)，启动轮询查询状态
        if ("90000000".equals(respCode)) {
            pollBusiOpenStatus(merchantOnboard.getHuifuId(), localApplyNo);
        } else if ("00000000".equals(respCode)) {
            // 直接成功，更新状态并调用微信实名认证
            merchantOnboard.setBusiOpenStatus("SUCCESS");
            onboardMapper.updateById(merchantOnboard);

            // 不在此处触发实名认证，等待协议签署完成后由 handleAgreementSignNotify 或 handleBusiOpenResultNotify 触发
            log.info("业务开通直接成功，等待协议签署后再触发实名认证: huifuId={}", merchantOnboard.getHuifuId());
        }

        log.info("商户业务开通请求已提交: localApplyNo={}, applyNo={}, huifuId={}", localApplyNo, applyNo, merchantOnboard.getHuifuId());
        return Result.success(200, "业务开通申请已提交", result.getData());
    }

    /**
     * 构建商户业务开通请求参数
     * @param enableWx 是否开通微信（Y/N）
     * @param enableAli 是否开通支付宝（Y/N）
     * @param enableUnion 是否开通银联二维码（Y/N）
     * @param enableBank 是否开通银行卡（Y/N）
     */
    private MerchantBusiOpenRequest buildBusiOpenRequest(MerchantOnboard merchantOnboard,
                                                          JSONObject payload,
                                                          String applyNo,
                                                          String enableWx,
                                                          String enableAli,
                                                          String enableUnion,
                                                          String enableBank) {
        MerchantBusiOpenRequest request = new MerchantBusiOpenRequest();

        // 基础参数
        request.setReqSeqId("BO" + System.currentTimeMillis());  // 自动生成请求流水号
        request.setReqDate(new SimpleDateFormat("yyyyMMdd").format(new Date()));

        request.setHuifuId(merchantOnboard.getHuifuId());  // 商户的汇付ID
        request.setUpperHuifuId(paymentChannelConfigService.getMerchantNo());  // 渠道商号
        request.setShortName(merchantOnboard.getShortName());

        // 手续费内扣
        request.setOutFeeFlag("2");

        // 开通在线退款和平台退款
        request.setOnlineRefund("Y");
        request.setPlatformRefund("Y");

        // 协议信息：使用电子协议
        JSONObject agreementInfo = new JSONObject();
        agreementInfo.put("agreement_type", "0");
        agreementInfo.put("message_send_type", "0");
        request.setAgreementInfo(agreementInfo.toJSONString());

        // 异步回调地址
        request.setAsyncReturnUrl(systemConfigService.getApiBaseUrl() + "/callback/merchant/onboard/notify/busiAudit");
        request.setBusiAsyncReturnUrl(systemConfigService.getApiBaseUrl() + "/callback/merchant/onboard/notify/busiResult");

        // 构建签约人信息（从进件数据提取法人信息）
        if (payload != null) {
            JSONObject signUserInfo = new JSONObject();

            // 签约人类型：LEGAL-法人
            signUserInfo.put("type", "LEGAL");
            // 法人姓名：企业用legalName，个体户用regName
            String legalName = getPayloadString(payload, "legalName", "legal_name");
            if (StrUtil.isBlank(legalName)) {
                legalName = getPayloadString(payload, "regName", "reg_name");
            }
            signUserInfo.put("name", legalName);
            signUserInfo.put("cert_no", getPayloadString(payload, "legalCertNo", "legal_cert_no"));
            // 优先使用法人手机号，其次联系人手机号
            String mobileNo = getPayloadString(payload, "legalMobileNo", "legal_mobile_no");
            if (StrUtil.isBlank(mobileNo)) {
                mobileNo = getPayloadString(payload, "contactMobileNo", "contact_mobile_no");
            }
            signUserInfo.put("mobile_no", mobileNo);

            log.info("构建签约人信息: merchantType={}, applyNo={}, signUserInfo={}", merchantOnboard.getMerchantType(), applyNo, signUserInfo.toJSONString());
            request.setSignUserInfo(signUserInfo.toJSONString());
        } else {
            log.warn("payload为空，无法构建签约人信息: applyNo={}", merchantOnboard.getApplyNo());
        }

        // 获取MCC类目编码
        String mcc = merchantOnboard.getMcc();
        // 微信支付宝MCC：优先使用专用字段，否则用通用mcc，最后默认5999
        String wxAipayMcc = merchantOnboard.getWxAipayMcc();
        String wxAliMcc = StrUtil.isNotBlank(wxAipayMcc) ? wxAipayMcc : (StrUtil.isNotBlank(mcc) ? mcc : "5999");
        // 银联银行卡MCC：优先使用专用字段，否则用通用mcc，最后默认5311
        String ylMcc = merchantOnboard.getYlMcc();
        String unionBankMcc = StrUtil.isNotBlank(ylMcc) ? ylMcc : (StrUtil.isNotBlank(mcc) ? mcc : "5311");

        // 默认费率
        String defaultFeeRate = "0.60";

        // 构建微信配置
        if ("Y".equals(enableWx)) {
            JSONArray wxConfList = new JSONArray();

            // 线下公众号
            {
                JSONObject wxConf = new JSONObject();
                wxConf.put("pay_scene", "2");  // 2=线下公众号
                wxConf.put("mcc", wxAliMcc);
                wxConf.put("fee_rate", "0.40");
                // 实名认证
                wxConf.put("is_check_real_name", "Y");
                wxConf.put("wx_real_name_info", buildWxRealNameInfo(merchantOnboard, payload));
                wxConfList.add(wxConf);
            }

            // 线下小程序
            {
                JSONObject wxConf = new JSONObject();
                wxConf.put("pay_scene", "3");  // 3=线下小程序
                wxConf.put("mcc", wxAliMcc);
                wxConf.put("fee_rate", defaultFeeRate);
                // 实名认证
                wxConf.put("is_check_real_name", "Y");
                wxConf.put("wx_real_name_info", buildWxRealNameInfo(merchantOnboard, payload));
                wxConfList.add(wxConf);
            }

            request.setWxConfList(wxConfList.toJSONString());
        }

        // 构建支付宝配置
        if ("Y".equals(enableAli)) {
            JSONArray aliConfList = new JSONArray();
            JSONObject aliConf = new JSONObject();
            aliConf.put("pay_scene", "1");  // 1=线下扫码
            aliConf.put("mcc", wxAliMcc);
            aliConf.put("fee_rate", defaultFeeRate);
            // 实名认证
            aliConf.put("is_check_real_name", "Y");
            aliConf.put("al_real_name_info", buildAliRealNameInfo(merchantOnboard, payload));
            aliConfList.add(aliConf);
            request.setAliConfList(aliConfList.toJSONString());
        }

        // 构建银联二维码配置
        if ("Y".equals(enableUnion)) {
            JSONArray unionConfList = new JSONArray();
            JSONObject unionConf = new JSONObject();
            unionConf.put("charge_cate_code", "03");              // 03=标准类
            unionConf.put("debit_fee_rate", defaultFeeRate);      // 借记卡费率
            unionConf.put("credit_fee_rate_up", defaultFeeRate);  // 贷记卡费率(>1000)
            unionConf.put("credit_fee_rate_down", defaultFeeRate);// 贷记卡费率(≤1000)
            unionConf.put("mcc", unionBankMcc);
            unionConfList.add(unionConf);
            request.setUnionConfList(unionConfList.toJSONString());
        }

        // 构建银行卡业务配置
        if ("Y".equals(enableBank)) {
            JSONObject bankCardConf = new JSONObject();
            bankCardConf.put("charge_cate_code", "03");           // 03=标准类
            bankCardConf.put("debit_fee_rate", defaultFeeRate);   // 借记卡费率
            bankCardConf.put("debit_fee_limit", "20.00");         // 借记卡封顶值（手续费最高20元）
            bankCardConf.put("credit_fee_rate", defaultFeeRate);  // 贷记卡费率
            bankCardConf.put("mcc", unionBankMcc);
            bankCardConf.put("is_open_small_flag", "0");          // 不开通小额双免
            bankCardConf.put("is_open_cloud_flag", "1");          // 开通云闪付
            request.setBankCardConf(bankCardConf.toJSONString());
        }

        return request;
    }

    @Override
    public OnboardStatusDTO status(Long userId) {
        MerchantOnboard mo = onboardMapper.selectOne(new LambdaQueryWrapper<MerchantOnboard>().eq(MerchantOnboard::getUserId, userId).orderByDesc(MerchantOnboard::getId).last("limit 1"));
        if (mo == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.code(), "未找到进件申请");
        }
        OnboardStatusDTO dto = new OnboardStatusDTO();
        dto.setApplyNo(mo.getApplyNo());
        dto.setStatus(mo.getStatus());
        dto.setStatusDesc(stateMachineService.getStatusDescription(mo.getStatus()));
        dto.setMerchantNo(null);
        dto.setChannel(null);
        dto.setRejectReason(mo.getRejectReason());
        dto.setUpdateTime(fmt(mo.getUpdateTime()));
        return dto;
    }


    @Override
    public OnboardDetailDTO detail(String applyNo) {
        MerchantOnboard mo = onboardMapper.selectOne(new LambdaQueryWrapper<MerchantOnboard>().eq(MerchantOnboard::getApplyNo, applyNo));
        if (mo == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.code(), "进件单不存在");
        }
        MerchantOnboardDetail last = detailMapper.selectOne(new LambdaQueryWrapper<MerchantOnboardDetail>().eq(MerchantOnboardDetail::getApplyNo, applyNo).orderByDesc(MerchantOnboardDetail::getVersion).last("limit 1"));
        OnboardDetailDTO dto = new OnboardDetailDTO();
        dto.setApplyNo(applyNo);
        dto.setStatus(mo.getStatus());
        dto.setPayloadJson(last == null ? null : last.getPayloadJson());
        dto.setVersion(last == null ? 0 : last.getVersion());
        dto.setUpdateTime(fmt(mo.getUpdateTime()));
        return dto;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public String resubmit(OnboardResubmitDTO dto) {
        MerchantOnboard mo = onboardMapper.selectOne(new LambdaQueryWrapper<MerchantOnboard>().eq(MerchantOnboard::getApplyNo, dto.getApplyNo()));
        if (mo == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.code(), "进件单不存在");
        }
        // 版本+1 存档补件
        MerchantOnboardDetail last = detailMapper.selectOne(new LambdaQueryWrapper<MerchantOnboardDetail>().eq(MerchantOnboardDetail::getApplyNo, dto.getApplyNo()).orderByDesc(MerchantOnboardDetail::getVersion).last("limit 1"));
        int nextVer = (last == null ? 1 : last.getVersion() + 1);
        MerchantOnboardDetail d = new MerchantOnboardDetail();
        d.setApplyNo(dto.getApplyNo());
        d.setVersion(nextVer);
        d.setPayloadJson(dto.getPayloadJson());
        d.setCreateTime(new Date());
        detailMapper.insert(d);

        // 使用状态机将状态转换为补件提交状态
        OnboardStatusTransitionDTO transition = OnboardStatusTransitionDTO.forResubmit(mo.getUserId(), "用户补件提交");

        if (stateMachineService.canTransition(mo.getStatus(), MerchantOnboardStateMachineService.STATUS_PENDING)) {
            stateMachineService.executeTransition(mo, MerchantOnboardStateMachineService.STATUS_PENDING, transition);
        } else {
            // 如果不能直接转为PENDING，则转为SUBMITTED重新审核
            stateMachineService.executeTransition(mo, MerchantOnboardStateMachineService.STATUS_SUBMITTED, transition);
        }

        mo.setUpdateTime(new Date());
        mo.setSupplementCount((mo.getSupplementCount() == null ? 0 : mo.getSupplementCount()) + 1);
        onboardMapper.updateById(mo);
        return mo.getApplyNo();
    }

    @Override
    @Transactional
    public String applyEnterprise(EnterpriseMerchantRequest dto, Long userId) {
        // 每个用户只允许一条进件记录：如已存在则复用 applyNo，后续走更新逻辑
        MerchantOnboard existing = onboardMapper.selectOne(
                new LambdaQueryWrapper<MerchantOnboard>()
                        .eq(MerchantOnboard::getUserId, userId)
                        .last("LIMIT 1"));
        String applyNo = (existing != null && StrUtil.isNotBlank(existing.getApplyNo()))
                ? existing.getApplyNo()
                : "ONB" + IdUtil.getSnowflakeNextIdStr();
        if (existing != null && StrUtil.isNotBlank(existing.getApplyNo())) {
            dto.setApplyNo(existing.getApplyNo());
        }
        MerchantOnboard entity = new MerchantOnboard();
        entity.setApplyNo(applyNo);
        entity.setUserId(userId);

        // 根据 ent_type 判断商户类型：ent_type=5 为个体工商户，其他为企业
        String merchantType = "5".equals(dto.getEntType()) ? "INDIVIDUAL" : "ENTERPRISE";
        // 如果前端传了 merchantType，优先使用前端的值
        if (StrUtil.isNotBlank(dto.getMerchantType())) {
            merchantType = dto.getMerchantType();
        }
        entity.setMerchantType(merchantType);

        entity.setMerchantName(dto.getRegName());
        entity.setShortName(dto.getShortName());
        entity.setMcc(dto.getMcc());
        entity.setWxAipayMcc(dto.getWxAipayMcc());
        entity.setYlMcc(dto.getYlMcc());
        entity.setProvince(dto.getProvId());
        entity.setCity(dto.getAreaId());
        entity.setDistrict(dto.getDistrictId());
        entity.setAddress(dto.getDetailAddr());
        // 使用状态机初始化状态
        entity.setStatus(MerchantOnboardStateMachineService.STATUS_SUBMITTED);
        entity.setChannelMask(0);
        entity.setCreateTime(new Date());
        entity.setUpdateTime(new Date());

        // 存档明细
        MerchantOnboardDetail detail = new MerchantOnboardDetail();
        detail.setApplyNo(applyNo);
        detail.setVersion(1);
        detail.setPayloadJson(JSONUtil.toJsonStr(dto));
        detail.setCreateTime(new Date());

        // 设置进件审核回调地址
        dto.setAsyncReturnUrl(systemConfigService.getApiBaseUrl() + "/callback/merchant/onboard/notify/basicdata");

        // === 同步部分：先存库，立即返回 ===
        if (StrUtil.isNotBlank(dto.getApplyNo())) {
            onboardMapper.update(entity, new LambdaUpdateWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getApplyNo, dto.getApplyNo())
                    .set(MerchantOnboard::getRejectReason, null)
                    .set(MerchantOnboard::getRejectReasonCode, null));
        } else {
            entity.setMerchantNo("M" + IdUtil.getSnowflakeNextIdStr());
            onboardMapper.insert(entity);
        }
        if (StrUtil.isNotBlank(dto.getApplyNo())) {
            detailMapper.update(detail, new LambdaQueryWrapper<MerchantOnboardDetail>().eq(MerchantOnboardDetail::getApplyNo, dto.getApplyNo()));
        } else {
            detailMapper.insert(detail);
        }

        // === 异步部分：在新线程中调用汇付 API ===
        final String finalApplyNo = applyNo;
        final String existingApplyNo = dto.getApplyNo();
        asyncExecutor.execute(() -> {
            try {
                long startTime = System.currentTimeMillis();
                Result<String> result = MerUtil.merchantBasicdataEnt(dto);
                logApiRequest("merchantBasicdataEnt", finalApplyNo, null, userId,
                        JSONUtil.toJsonStr(dto), result, startTime);
                if (result.getCode() != 200) {
                    throw new RuntimeException(result.getMessage());
                }
                JSONObject object = JSONObject.parseObject(result.getData());
                String huifuId = object.getString("huifu_id");
                String huifuApplyNo = object.getString("apply_no");
                if (StrUtil.isBlank(huifuApplyNo)) {
                    huifuApplyNo = dto.getReqSeqId();
                }
                String tokenNo = object.getString("token_no");
                Date now = new Date();

                // 更新汇付返回的字段
                onboardMapper.update(null,
                        new LambdaUpdateWrapper<MerchantOnboard>()
                                .eq(MerchantOnboard::getApplyNo, finalApplyNo)
                                .set(MerchantOnboard::getHuifuId, huifuId)
                                .set(MerchantOnboard::getHuifuApplyNo, huifuApplyNo)
                                .set(MerchantOnboard::getTokenNo, tokenNo)
                                .set(MerchantOnboard::getUpdateTime, now));
                // 更新 detail 的结果
                detailMapper.update(null,
                        new LambdaUpdateWrapper<MerchantOnboardDetail>()
                                .eq(MerchantOnboardDetail::getApplyNo, finalApplyNo)
                                .set(MerchantOnboardDetail::getResultJson, result.getData()));

                // 根据响应码处理
                String respCode = object.getString("resp_code");
                if ("90000000".equals(respCode) || "00000000".equals(respCode)) {
                    pollOnboardStatus(huifuId, finalApplyNo);
                }
            } catch (Exception e) {
                log.error("异步提交企业进件失败: applyNo={}, error={}", finalApplyNo, e.getMessage(), e);
                Date now = new Date();
                onboardMapper.update(null,
                        new LambdaUpdateWrapper<MerchantOnboard>()
                                .eq(MerchantOnboard::getApplyNo, finalApplyNo)
                                .set(MerchantOnboard::getStatus, MerchantOnboardStateMachineService.STATUS_REJECTED)
                                .set(MerchantOnboard::getRejectReason, "提交汇付失败: " + e.getMessage())
                                .set(MerchantOnboard::getUpdateTime, now));
            }
        });

        return applyNo;
    }

    @Override
    public String applyIndividual(IndividualMerchantRequest dto, Long userId) {
        // 每个用户只允许一条进件记录：如已存在则复用 applyNo，后续走更新逻辑
        MerchantOnboard existing = onboardMapper.selectOne(
                new LambdaQueryWrapper<MerchantOnboard>()
                        .eq(MerchantOnboard::getUserId, userId)
                        .last("LIMIT 1"));
        String applyNo = (existing != null && StrUtil.isNotBlank(existing.getApplyNo()))
                ? existing.getApplyNo()
                : "ONB" + IdUtil.getSnowflakeNextIdStr();
        if (existing != null && StrUtil.isNotBlank(existing.getApplyNo())) {
            dto.setApplyNo(existing.getApplyNo());
        }
        MerchantOnboard entity = new MerchantOnboard();
        entity.setApplyNo(applyNo);
        entity.setUserId(userId);
        entity.setMerchantType(dto.getMerchantType());
        entity.setMerchantName(dto.getRegName());
        entity.setShortName(dto.getShortName());
        entity.setMcc(dto.getMcc());
        entity.setWxAipayMcc(dto.getWxAipayMcc());
        entity.setYlMcc(dto.getYlMcc());
        entity.setProvince(dto.getProvId());
        entity.setCity(dto.getAreaId());
        entity.setDistrict(dto.getDistrictId());
        entity.setAddress(dto.getDetailAddr());
        // 使用状态机初始化状态
        entity.setStatus(MerchantOnboardStateMachineService.STATUS_SUBMITTED);
        entity.setChannelMask(0);
        entity.setCreateTime(new Date());
        entity.setUpdateTime(new Date());

        // 存档明细
        MerchantOnboardDetail detail = new MerchantOnboardDetail();
        detail.setApplyNo(applyNo);
        detail.setVersion(1);
        detail.setPayloadJson(JSONUtil.toJsonStr(dto));
        detail.setCreateTime(new Date());

        // 设置进件审核回调地址
        dto.setAsyncReturnUrl(systemConfigService.getApiBaseUrl() + "/callback/merchant/onboard/notify/basicdata");

        // === 同步部分：先存库，立即返回 ===
        if (StrUtil.isNotBlank(dto.getApplyNo())) {
            onboardMapper.update(entity, new LambdaUpdateWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getApplyNo, dto.getApplyNo())
                    .set(MerchantOnboard::getRejectReason, null)
                    .set(MerchantOnboard::getRejectReasonCode, null));
        } else {
            entity.setMerchantNo("M" + IdUtil.getSnowflakeNextIdStr());
            onboardMapper.insert(entity);
        }
        if (StrUtil.isNotBlank(dto.getApplyNo())) {
            detailMapper.update(detail, new LambdaQueryWrapper<MerchantOnboardDetail>().eq(MerchantOnboardDetail::getApplyNo, dto.getApplyNo()));
        } else {
            detailMapper.insert(detail);
        }

        // === 异步部分：在新线程中调用汇付 API ===
        final String finalApplyNo = applyNo;
        asyncExecutor.execute(() -> {
            try {
                long startTime = System.currentTimeMillis();
                Result<String> result = MerUtil.merchantBasicdataEnt(dto);
                logApiRequest("merchantBasicdataEnt", finalApplyNo, null, userId,
                        JSONUtil.toJsonStr(dto), result, startTime);
                if (result.getCode() != 200) {
                    throw new RuntimeException(result.getMessage());
                }
                JSONObject object = JSONObject.parseObject(result.getData());
                String huifuId = object.getString("huifu_id");
                String huifuApplyNo = object.getString("apply_no");
                if (StrUtil.isBlank(huifuApplyNo)) {
                    huifuApplyNo = dto.getReqSeqId();
                }
                String tokenNo = object.getString("token_no");
                Date now = new Date();

                // 更新汇付返回的字段
                onboardMapper.update(null,
                        new LambdaUpdateWrapper<MerchantOnboard>()
                                .eq(MerchantOnboard::getApplyNo, finalApplyNo)
                                .set(MerchantOnboard::getHuifuId, huifuId)
                                .set(MerchantOnboard::getHuifuApplyNo, huifuApplyNo)
                                .set(MerchantOnboard::getTokenNo, tokenNo)
                                .set(MerchantOnboard::getUpdateTime, now));
                // 更新 detail 的结果
                detailMapper.update(null,
                        new LambdaUpdateWrapper<MerchantOnboardDetail>()
                                .eq(MerchantOnboardDetail::getApplyNo, finalApplyNo)
                                .set(MerchantOnboardDetail::getResultJson, result.getData()));

                // 根据响应码处理
                String respCode = object.getString("resp_code");
                if ("90000000".equals(respCode) || "00000000".equals(respCode)) {
                    pollOnboardStatus(huifuId, finalApplyNo);
                }
            } catch (Exception e) {
                log.error("异步提交个体户进件失败: applyNo={}, error={}", finalApplyNo, e.getMessage(), e);
                Date now = new Date();
                onboardMapper.update(null,
                        new LambdaUpdateWrapper<MerchantOnboard>()
                                .eq(MerchantOnboard::getApplyNo, finalApplyNo)
                                .set(MerchantOnboard::getStatus, MerchantOnboardStateMachineService.STATUS_REJECTED)
                                .set(MerchantOnboard::getRejectReason, "提交汇付失败: " + e.getMessage())
                                .set(MerchantOnboard::getUpdateTime, now));
            }
        });

        return applyNo;
    }

    @Override
    public String applyPersonal(PersonalMerchantRequest dto, Long userId) {
        // 固定上级汇付号
        dto.setUpperHuifuId(paymentChannelConfigService.getMerchantNo());

        // 每个用户只允许一条进件记录：如已存在则复用 applyNo，后续走更新逻辑
        MerchantOnboard existing = onboardMapper.selectOne(
                new LambdaQueryWrapper<MerchantOnboard>()
                        .eq(MerchantOnboard::getUserId, userId)
                        .last("LIMIT 1"));
        String applyNo = (existing != null && StrUtil.isNotBlank(existing.getApplyNo()))
                ? existing.getApplyNo()
                : "ONB" + IdUtil.getSnowflakeNextIdStr();
        if (existing != null && StrUtil.isNotBlank(existing.getApplyNo())) {
            dto.setApplyNo(existing.getApplyNo());
        }
        MerchantOnboard entity = new MerchantOnboard();
        entity.setApplyNo(applyNo);
        entity.setUserId(userId);
        entity.setMerchantType("PERSONAL");
        entity.setMerchantName(dto.getRegName());
        entity.setShortName(dto.getShortName());
        entity.setMcc(dto.getMcc());
        entity.setWxAipayMcc(dto.getWxAipayMcc());
        entity.setYlMcc(dto.getYlMcc());
        entity.setProvince(dto.getProvId());
        entity.setCity(dto.getAreaId());
        entity.setDistrict(dto.getDistrictId());
        entity.setAddress(dto.getDetailAddr());
        // 使用状态机初始化状态
        entity.setStatus(MerchantOnboardStateMachineService.STATUS_SUBMITTED);
        entity.setChannelMask(0);
        entity.setCreateTime(new Date());
        entity.setUpdateTime(new Date());

        // 存档明细
        MerchantOnboardDetail detail = new MerchantOnboardDetail();
        detail.setApplyNo(applyNo);
        detail.setVersion(1);
        detail.setPayloadJson(JSONUtil.toJsonStr(dto));
        detail.setCreateTime(new Date());

        // 设置进件审核回调地址
        dto.setAsyncReturnUrl(systemConfigService.getApiBaseUrl() + "/callback/merchant/onboard/notify/basicdata");

        // === 同步部分：先存库，立即返回 ===
        if (StrUtil.isNotBlank(dto.getApplyNo())) {
            onboardMapper.update(entity, new LambdaUpdateWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getApplyNo, dto.getApplyNo())
                    .set(MerchantOnboard::getRejectReason, null)
                    .set(MerchantOnboard::getRejectReasonCode, null));
        } else {
            entity.setMerchantNo("M" + IdUtil.getSnowflakeNextIdStr());
            onboardMapper.insert(entity);
        }
        if (StrUtil.isNotBlank(dto.getApplyNo())) {
            detailMapper.update(detail, new LambdaQueryWrapper<MerchantOnboardDetail>().eq(MerchantOnboardDetail::getApplyNo, dto.getApplyNo()));
        } else {
            detailMapper.insert(detail);
        }

        // === 异步部分：在新线程中调用汇付 API ===
        final String finalApplyNo = applyNo;
        asyncExecutor.execute(() -> {
            try {
                long startTime = System.currentTimeMillis();
                Result<String> result = MerUtil.merchantBasicdataIndv(dto);
                logApiRequest("merchantBasicdataIndv", finalApplyNo, null, userId,
                        JSONUtil.toJsonStr(dto), result, startTime);
                if (result.getCode() != 200) {
                    throw new RuntimeException(result.getMessage());
                }
                JSONObject object = JSONObject.parseObject(result.getData());
                String huifuId = object.getString("huifu_id");
                String huifuApplyNo = object.getString("apply_no");
                if (StrUtil.isBlank(huifuApplyNo)) {
                    huifuApplyNo = dto.getReqSeqId();
                }
                String tokenNo = object.getString("token_no");
                Date now = new Date();

                // 更新汇付返回的字段
                onboardMapper.update(null,
                        new LambdaUpdateWrapper<MerchantOnboard>()
                                .eq(MerchantOnboard::getApplyNo, finalApplyNo)
                                .set(MerchantOnboard::getHuifuId, huifuId)
                                .set(MerchantOnboard::getHuifuApplyNo, huifuApplyNo)
                                .set(MerchantOnboard::getTokenNo, tokenNo)
                                .set(MerchantOnboard::getUpdateTime, now));
                // 更新 detail 的结果
                detailMapper.update(null,
                        new LambdaUpdateWrapper<MerchantOnboardDetail>()
                                .eq(MerchantOnboardDetail::getApplyNo, finalApplyNo)
                                .set(MerchantOnboardDetail::getResultJson, result.getData()));

                // 根据响应码处理
                String respCode = object.getString("resp_code");
                if ("90000000".equals(respCode) || "00000000".equals(respCode)) {
                    pollOnboardStatus(huifuId, finalApplyNo);
                }
            } catch (Exception e) {
                log.error("异步提交个人进件失败: applyNo={}, error={}", finalApplyNo, e.getMessage(), e);
                Date now = new Date();
                onboardMapper.update(null,
                        new LambdaUpdateWrapper<MerchantOnboard>()
                                .eq(MerchantOnboard::getApplyNo, finalApplyNo)
                                .set(MerchantOnboard::getStatus, MerchantOnboardStateMachineService.STATUS_REJECTED)
                                .set(MerchantOnboard::getRejectReason, "提交汇付失败: " + e.getMessage())
                                .set(MerchantOnboard::getUpdateTime, now));
            }
        });

        return applyNo;
    }

    @Override
    public String merchantUploadFile(MultipartFile file, String fileType) {
        Map<String, Object> res = null;
        File tempFile = null;
        try {
            tempFile = FileUtil.convertMultipartFileToFile(file);
            res = MerUtil.merchantUploadFile(tempFile, fileType);
        } catch (IOException e) {
            throw new RuntimeException(e);
        } finally {
            if (tempFile != null) {
                tempFile.delete();
            }
        }
        return JSON.parseObject(res.get("data").toString()).getJSONObject("data").getString("file_id");
    }

    @Override
    public MerchantOnboard getMerchant(String type) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return null;
        MerchantOnboard merchantOnboard = onboardMapper.selectOne(new LambdaQueryWrapper<MerchantOnboard>().eq(MerchantOnboard::getUserId, userId).eq(MerchantOnboard::getMerchantType, type));
        if (merchantOnboard == null) return null;
        MerchantOnboardDetail merchantOnboardDetail = detailMapper.selectOne(new LambdaQueryWrapper<MerchantOnboardDetail>().eq(MerchantOnboardDetail::getApplyNo, merchantOnboard.getApplyNo()).orderByDesc(MerchantOnboardDetail::getVersion).last("limit 1"));
        if (merchantOnboardDetail == null) return null;
        merchantOnboardDetail.setPayload(JSONObject.parseObject(merchantOnboardDetail.getPayloadJson()));
        merchantOnboard.setDetail(merchantOnboardDetail);
        return merchantOnboard;
    }

    @Override
    public Result<String> notifyBasicdata(JSONObject requestObj) {
        MerchantOnboard merchantOnboard = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getHuifuId, requestObj.getString("huifu_id"))
        );
        if (merchantOnboard == null) {
            log.error("商户回调通知：未找到商户记录，huifu_id={}", requestObj.getString("huifu_id"));
            return Result.error("商户记录不存在");
        }

        if (!StrUtil.equals("200", requestObj.getString("resp_code"))) {
            merchantOnboard.setRejectReasonCode(requestObj.getString("resp_code"));
            merchantOnboard.setRejectReason(requestObj.getString("resp_desc"));
            onboardMapper.updateById(merchantOnboard);
            return Result.error(requestObj.getString("resp_desc"));
        }

        String auditStatus = requestObj.getString("audit_status");
        switch (auditStatus) {
            case "Y":
                merchantOnboard.setStatus(MerchantOnboardStateMachineService.STATUS_APPROVED);
                break;
            case "N":
            case "F":
                merchantOnboard.setStatus(MerchantOnboardStateMachineService.STATUS_REJECTED);
                break;
        }
        merchantOnboard.setReviewTime(new Date());
        merchantOnboard.setReviewComment(requestObj.getString("audit_desc"));
        onboardMapper.updateById(merchantOnboard);

        // 审核通过后自动触发业务开通
        if ("Y".equals(auditStatus)) {
            try {
                log.info("进件审核通过，自动触发业务开通: applyNo={}, huifuId={}",
                    merchantOnboard.getApplyNo(), merchantOnboard.getHuifuId());
                Result<String> busiResult = openMerchantBusi(merchantOnboard.getUserId(), merchantOnboard.getHuifuId(), null);
                if (busiResult.getCode() != 200) {
                    log.warn("自动业务开通失败: {}", busiResult.getMessage());
                }
            } catch (Exception e) {
                log.error("自动业务开通异常: applyNo={}, error={}",
                    merchantOnboard.getApplyNo(), e.getMessage(), e);
                // 业务开通失败不影响回调结果，后续可手动开通
            }
        }

        return Result.success();
    }

    // ==================== API日志记录 ====================

    /**
     * 记录主动调用汇付API的日志
     */
    private void logApiRequest(String apiName, String applyNo, String huifuId, Long userId,
                               String requestData, Result<?> result, long startTime) {
        try {
            MerchantOnboardLog logEntry = new MerchantOnboardLog();
            logEntry.setLogType("REQUEST");
            logEntry.setApiName(apiName);
            logEntry.setApplyNo(applyNo);
            logEntry.setHuifuId(huifuId);
            logEntry.setUserId(userId);
            logEntry.setRequestData(requestData);
            logEntry.setCostMs((int) (System.currentTimeMillis() - startTime));
            logEntry.setCreateTime(new Date());

            if (result != null) {
                logEntry.setSuccess(result.getCode() == 200);
                if (result.getData() instanceof String) {
                    logEntry.setResponseData((String) result.getData());
                    try {
                        JSONObject respObj = JSONObject.parseObject((String) result.getData());
                        logEntry.setRespCode(respObj.getString("resp_code"));
                        logEntry.setRespDesc(respObj.getString("resp_desc"));
                    } catch (Exception ignored) {
                    }
                } else if (result.getData() instanceof Map) {
                    logEntry.setResponseData(JSON.toJSONString(result.getData()));
                }
                if (!Boolean.TRUE.equals(logEntry.getSuccess())) {
                    logEntry.setRespDesc(result.getMessage());
                }
            } else {
                logEntry.setSuccess(false);
            }

            onboardLogMapper.insert(logEntry);
        } catch (Exception e) {
            log.warn("记录API日志失败: apiName={}, error={}", apiName, e.getMessage());
        }
    }

    /**
     * 记录汇付回调日志
     */
    private void logCallback(String apiName, String huifuId, Long userId, String applyNo,
                             JSONObject callbackData, Result<?> processResult) {
        try {
            MerchantOnboardLog logEntry = new MerchantOnboardLog();
            logEntry.setLogType("CALLBACK");
            logEntry.setApiName(apiName);
            logEntry.setHuifuId(huifuId);
            logEntry.setUserId(userId);
            logEntry.setApplyNo(applyNo);
            logEntry.setRequestData(callbackData != null ? callbackData.toJSONString() : null);
            logEntry.setCreateTime(new Date());

            if (processResult != null) {
                logEntry.setSuccess(processResult.getCode() == 200);
                logEntry.setResponseData(JSON.toJSONString(processResult));
                if (processResult.getCode() != 200) {
                    logEntry.setRespDesc(processResult.getMessage());
                }
            }

            if (callbackData != null) {
                logEntry.setRespCode(callbackData.getString("sub_resp_code"));
                if (logEntry.getRespDesc() == null) {
                    logEntry.setRespDesc(callbackData.getString("sub_resp_desc"));
                }
            }

            onboardLogMapper.insert(logEntry);
        } catch (Exception e) {
            log.warn("记录回调日志失败: apiName={}, error={}", apiName, e.getMessage());
        }
    }

    // ==================== 汇付统一回调处理 ====================

    /**
     * 回调类型枚举
     */
    private enum HuifuNotifyType {
        BASICDATA_AUDIT,      // 进件审核回调
        BUSI_OPEN_AUDIT,      // 业务开通申请单审核回调
        BUSI_OPEN_RESULT,     // 业务开通结果回调（微信/支付宝/银联等）
        AGREEMENT_SIGN,       // 电子协议签署回调
        UNKNOWN               // 未知类型
    }

    @Override
    public Result<String> handleHuifuNotify(JSONObject requestObj) {
        log.info("汇付统一回调接收: {}", requestObj);

        // 1. 判断回调类型
        HuifuNotifyType notifyType = determineNotifyType(requestObj);
        log.info("回调类型判断结果: {}", notifyType);

        // 2. 根据类型分发到对应处理方法
        switch (notifyType) {
            case BUSI_OPEN_RESULT:
                return handleBusiOpenResultNotify(requestObj);
            case AGREEMENT_SIGN:
                return handleAgreementSignNotify(requestObj);
            case BUSI_OPEN_AUDIT:
                return handleBusiOpenAuditNotify(requestObj);
            case BASICDATA_AUDIT:
            default:
                return handleBasicdataAuditNotify(requestObj);
        }
    }

    /**
     * 进件审核回调处理（独立接口）
     */
    @Override
    public Result<String> handleBasicdataNotify(JSONObject requestObj) {
        log.info("进件审核回调（独立接口）: {}", requestObj);
        // 解析 data 字段
        JSONObject data = requestObj.getJSONObject("data");
        if (data == null) {
            data = requestObj;  // 兼容直接传递 data 内容的情况
        }
        return handleBasicdataAuditNotify(data);
    }

    /**
     * 业务开通审核回调处理（独立接口）
     */
    @Override
    public Result<String> handleBusiAuditNotify(JSONObject requestObj) {
        log.info("业务开通审核回调（独立接口）: {}", requestObj);
        // 解析 data 字段
        JSONObject data = requestObj.getJSONObject("data");
        if (data == null) {
            data = requestObj;
        }
        return handleBusiOpenAuditNotify(data);
    }

    /**
     * 业务开通结果回调处理（独立接口）
     */
    @Override
    public Result<String> handleBusiResultNotify(JSONObject requestObj) {
        log.info("业务开通结果回调（独立接口）: {}", requestObj);
        // 解析 data 字段
        JSONObject data = requestObj.getJSONObject("data");
        if (data == null) {
            data = requestObj;
        }
        return handleBusiOpenResultNotify(data);
    }

    /**
     * 电子协议签署回调处理（独立接口）
     */
    @Override
    public Result<String> handleAgreementNotify(JSONObject requestObj) {
        log.info("电子协议签署回调（独立接口）: {}", requestObj);
        // 解析 data 字段
        JSONObject data = requestObj.getJSONObject("data");
        if (data == null) {
            data = requestObj;
        }
        return handleAgreementSignNotify(data);
    }

    /**
     * 微信商户配置回调处理
     * 异步返回参数：sub_resp_code, sub_resp_desc, huifu_id, result_list, ord_id 等
     */
    @Override
    public Result<String> handleWxConfigNotify(JSONObject requestObj) {
        log.info("微信商户配置回调: {}", requestObj);

        // 解析 data 字段
        JSONObject data = requestObj.getJSONObject("data");
        if (data == null) {
            data = requestObj;
        }

        String subRespCode = data.getString("sub_resp_code");
        String subRespDesc = data.getString("sub_resp_desc");
        String huifuId = data.getString("huifu_id");
        String resultList = data.getString("result_list");
        String ordId = data.getString("ord_id");
        String reqSeqId = StrUtil.blankToDefault(data.getString("req_seq_id"), ordId);

        log.info("微信商户配置回调: huifuId={}, subRespCode={}, subRespDesc={}, resultList={}",
                huifuId, subRespCode, subRespDesc, resultList);

        // 回调方返回应答
        if (StrUtil.isNotBlank(ordId)) {
            log.info("微信商户配置回调应答: RECV_ORD_ID_{}", ordId);
        }

        MerchantOnboard merchantOnboard = null;
        if (StrUtil.isNotBlank(huifuId)) {
            merchantOnboard = onboardMapper.selectOne(
                new LambdaQueryWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getHuifuId, huifuId)
            );
        }

        // 解析 result_list 中的 config_stat（S=成功 F=失败）
        String configStat = null;
        if (StrUtil.isNotBlank(resultList)) {
            try {
                JSONArray resultArray = JSONArray.parseArray(resultList);
                if (resultArray != null && !resultArray.isEmpty()) {
                    configStat = resultArray.getJSONObject(0).getString("config_stat");
                }
            } catch (Exception e) {
                log.warn("解析微信配置 result_list 失败: {}", resultList);
            }
        }

        if ("00000000".equals(subRespCode) && "S".equals(configStat)) {
            log.info("微信商户配置成功: huifuId={}", huifuId);
            if (merchantOnboard != null) {
                Date now = new Date();
                int updated = onboardMapper.update(null,
                    new LambdaUpdateWrapper<MerchantOnboard>()
                        .eq(MerchantOnboard::getId, merchantOnboard.getId())
                        .eq(MerchantOnboard::getWxConfigStatus, "TRIGGERING")
                        .set(MerchantOnboard::getWxStatus, "Y")
                        .set(MerchantOnboard::getWxConfigStatus, "SUCCESS")
                        .set(MerchantOnboard::getWxConfigError, null)
                        .set(MerchantOnboard::getWxConfigReqSeqId, reqSeqId)
                        .set(MerchantOnboard::getBusiOpenError, null)
                        .set(MerchantOnboard::getUpdateTime, now)
                );
                if (updated == 0) {
                    // 历史实现丢掉了 affected 返回值：回调迟到时状态可能已被兜底任务回滚为 INIT、
                    // 或被人工重置，CAS 更新 0 行后没人再处理 → 汇付其实已绑定成功，本系统永远停在“绑定中”。
                    // 这里补一次幂等更新（只要求“当前还不是 SUCCESS”），确保迟到但成功的回调不会丢失。
                    log.warn("[微信商户绑定] 成功回调 CAS 未命中（原状态={}），执行幂等补偿: huifuId={}, ordId={}, reqSeqId={}",
                            merchantOnboard.getWxConfigStatus(), huifuId, ordId, reqSeqId);
                    int compensated = onboardMapper.update(null,
                        new LambdaUpdateWrapper<MerchantOnboard>()
                            .eq(MerchantOnboard::getId, merchantOnboard.getId())
                            .and(w -> w
                                .isNull(MerchantOnboard::getWxConfigStatus)
                                .or().ne(MerchantOnboard::getWxConfigStatus, "SUCCESS")
                            )
                            .set(MerchantOnboard::getWxStatus, "Y")
                            .set(MerchantOnboard::getWxConfigStatus, "SUCCESS")
                            .set(MerchantOnboard::getWxConfigError, null)
                            .set(MerchantOnboard::getWxConfigReqSeqId, reqSeqId)
                            .set(MerchantOnboard::getBusiOpenError, null)
                            .set(MerchantOnboard::getUpdateTime, now)
                    );
                    if (compensated > 0) {
                        log.warn("[微信商户绑定] 迟到成功回调已按幂等补偿落库: huifuId={}, reqSeqId={}",
                                huifuId, reqSeqId);
                    } else {
                        // 到这里的唯一情况是并发下已被其它线程置为 SUCCESS；仍完整记录可核对信息，不做静默丢弃
                        MerchantOnboard latest = onboardMapper.selectById(merchantOnboard.getId());
                        log.warn("[微信商户绑定] 迟到成功回调未落库，请人工核对：huifuId={}, ordId={}, reqSeqId={}, "
                                        + "当前 wxStatus={}, wxConfigStatus={}, retryCount={}, triggerTime={}, applyNo={}",
                                huifuId, ordId, reqSeqId,
                                latest != null ? latest.getWxStatus() : null,
                                latest != null ? latest.getWxConfigStatus() : null,
                                latest != null ? latest.getWxConfigRetryCount() : null,
                                latest != null ? latest.getWxConfigTriggerTime() : null,
                                merchantOnboard.getApplyNo());
                    }
                }
            }
            Result<String> result = Result.success("RECV_ORD_ID_" + ordId);
            logCallback("notify/wxConfig", huifuId,
                    merchantOnboard != null ? merchantOnboard.getUserId() : null,
                    merchantOnboard != null ? merchantOnboard.getApplyNo() : null,
                    requestObj, result);
            return result;
        } else {
            log.warn("微信商户配置失败: huifuId={}, subRespCode={}, subRespDesc={}, configStat={}",
                    huifuId, subRespCode, subRespDesc, configStat);
            if (merchantOnboard != null) {
                String errorMsg = StrUtil.isNotBlank(subRespDesc) ? translateWxConfigError(subRespDesc) : "微信商户绑定失败";
                int retryCount = merchantOnboard.getWxConfigRetryCount() == null ? 0 : merchantOnboard.getWxConfigRetryCount();
                boolean exhausted = retryCount >= WX_CONFIG_MAX_RETRY_COUNT;
                Date now = new Date();

                LambdaUpdateWrapper<MerchantOnboard> uw = new LambdaUpdateWrapper<MerchantOnboard>()
                        .eq(MerchantOnboard::getId, merchantOnboard.getId())
                        .eq(MerchantOnboard::getWxConfigStatus, "TRIGGERING")
                        .set(MerchantOnboard::getWxConfigStatus, "FAILED")
                        .set(MerchantOnboard::getWxConfigError, errorMsg)
                        .set(MerchantOnboard::getWxConfigReqSeqId, reqSeqId)
                        .set(MerchantOnboard::getBusiOpenError, errorMsg)
                        .set(MerchantOnboard::getUpdateTime, now);
                if (exhausted) {
                    uw.set(MerchantOnboard::getWxStatus, "N");
                }
                int failedUpdated = onboardMapper.update(null, uw);
                if (failedUpdated == 0) {
                    // 失败回调同样不能静默丢弃：此处不做“幂等补偿”，避免把已经 SUCCESS 的记录改回 FAILED，
                    // 只记录足够人工判断的信息。
                    MerchantOnboard latest = onboardMapper.selectById(merchantOnboard.getId());
                    log.warn("[微信商户绑定] 失败回调 CAS 未命中（原状态={}），请人工核对该次绑定结果：huifuId={}, ordId={}, "
                                    + "reqSeqId={}, errorMsg={}, 当前 wxStatus={}, wxConfigStatus={}, retryCount={}",
                            merchantOnboard.getWxConfigStatus(), huifuId, ordId, reqSeqId, errorMsg,
                            latest != null ? latest.getWxStatus() : null,
                            latest != null ? latest.getWxConfigStatus() : null,
                            latest != null ? latest.getWxConfigRetryCount() : null);
                }
            }
            Result<String> result = Result.success("RECV_ORD_ID_" + ordId);
            logCallback("notify/wxConfig", huifuId,
                    merchantOnboard != null ? merchantOnboard.getUserId() : null,
                    merchantOnboard != null ? merchantOnboard.getApplyNo() : null,
                    requestObj, result);
            return result;
        }
    }

    /**
     * 判断回调类型
     */
    private HuifuNotifyType determineNotifyType(JSONObject requestObj) {
        String notifyType = requestObj.getString("notify_type");

        // 1. 业务开通结果回调：notify_type 为 W/A/U/B/E/J/I
        if (StrUtil.isNotBlank(notifyType)) {
            if ("W".equals(notifyType) || "A".equals(notifyType) ||
                "U".equals(notifyType) || "B".equals(notifyType) ||
                "E".equals(notifyType) || "J".equals(notifyType) ||
                "I".equals(notifyType)) {
                return HuifuNotifyType.BUSI_OPEN_RESULT;
            }
        }

        // 2. 电子协议签署回调：包含 agreement_info_list
        if (requestObj.containsKey("agreement_info_list")) {
            return HuifuNotifyType.AGREEMENT_SIGN;
        }

        // 3. 有 audit_status 的回调，需要进一步判断是进件还是业务开通
        if (requestObj.containsKey("audit_status")) {
            String huifuId = requestObj.getString("huifu_id");
            // 查询商户状态来判断
            MerchantOnboard merchant = onboardMapper.selectOne(
                new LambdaQueryWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getHuifuId, huifuId)
            );
            if (merchant != null) {
                // 如果商户已经是 APPROVED 状态，说明是业务开通审核回调
                if (MerchantOnboardStateMachineService.STATUS_APPROVED.equals(merchant.getStatus())) {
                    return HuifuNotifyType.BUSI_OPEN_AUDIT;
                }
            }
            // 否则是进件审核回调
            return HuifuNotifyType.BASICDATA_AUDIT;
        }

        return HuifuNotifyType.UNKNOWN;
    }

    /**
     * 处理进件审核回调
     */
    private Result<String> handleBasicdataAuditNotify(JSONObject requestObj) {
        log.info("处理进件审核回调: {}", requestObj);

        String huifuId = requestObj.getString("huifu_id");
        MerchantOnboard merchantOnboard = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getHuifuId, huifuId)
        );
        if (merchantOnboard == null) {
            log.error("进件审核回调：未找到商户记录，huifu_id={}", huifuId);
            Result<String> errorResult = Result.error("商户记录不存在");
            logCallback("notify/basicdata", huifuId, null, null, requestObj, errorResult);
            return errorResult;
        }

        // 检查响应码
        String subRespCode = requestObj.getString("sub_resp_code");
        if (!"00000000".equals(subRespCode)) {
            merchantOnboard.setRejectReasonCode(subRespCode);
            merchantOnboard.setRejectReason(requestObj.getString("sub_resp_desc"));
            onboardMapper.updateById(merchantOnboard);
            Result<String> errorResult = Result.error(requestObj.getString("sub_resp_desc"));
            logCallback("notify/basicdata", huifuId, merchantOnboard.getUserId(),
                    merchantOnboard.getApplyNo(), requestObj, errorResult);
            return errorResult;
        }

        // 处理审核结果
        String auditStatus = requestObj.getString("audit_status");
        switch (auditStatus) {
            case "Y":
                merchantOnboard.setStatus(MerchantOnboardStateMachineService.STATUS_APPROVED);
                break;
            case "N":
            case "F":
                merchantOnboard.setStatus(MerchantOnboardStateMachineService.STATUS_REJECTED);
                merchantOnboard.setRejectReason(requestObj.getString("audit_desc"));
                break;
        }
        merchantOnboard.setReviewTime(new Date());
        merchantOnboard.setReviewComment(requestObj.getString("audit_desc"));
        merchantOnboard.setUpdateTime(new Date());
        onboardMapper.updateById(merchantOnboard);

        // 审核通过后，查询完整商户信息并保存
        if ("Y".equals(auditStatus)) {
            try {
                log.info("进件审核通过，查询商户完整信息: huifuId={}", huifuId);
                Result<Map<String, Object>> queryResult = MerUtil.queryMerchantBasicdata(huifuId);
                if (queryResult.getCode() == 200 && queryResult.getData() != null) {
                    // 保存 mer_stat
                    String merStat = StrUtil.toString(queryResult.getData().get("mer_stat"));
                    if (StrUtil.isNotBlank(merStat)) {
                        merchantOnboard.setMerStat(merStat);
                    }
                    merchantOnboard.setLastQueryTime(new Date());
                    onboardMapper.updateById(merchantOnboard);

                    // 同步结算银行卡到 user_bank_card 表
                    syncSettlementCardToBankCard(merchantOnboard.getUserId(), huifuId, queryResult.getData());

                    // 保存查询结果到 detail 表
                    saveQueryResult(merchantOnboard.getApplyNo(), queryResult.getData());
                    log.info("进件审核回调：商户信息已保存, huifuId={}, merStat={}", huifuId, merStat);
                }
            } catch (Exception e) {
                log.warn("进件审核回调：查询商户信息失败, huifuId={}, error={}", huifuId, e.getMessage());
            }

            // 自动触发业务开通
            try {
                log.info("进件审核通过，自动触发业务开通: applyNo={}, huifuId={}",
                    merchantOnboard.getApplyNo(), merchantOnboard.getHuifuId());
                Result<String> busiResult = openMerchantBusi(merchantOnboard.getUserId(), merchantOnboard.getHuifuId(), null);
                if (busiResult.getCode() != 200) {
                    log.warn("自动业务开通失败: {}", busiResult.getMessage());
                }
            } catch (Exception e) {
                log.error("自动业务开通异常: applyNo={}, error={}",
                    merchantOnboard.getApplyNo(), e.getMessage(), e);
            }
        }

        log.info("进件审核回调处理完成: huifuId={}, auditStatus={}", huifuId, auditStatus);
        Result<String> okResult = Result.success();
        logCallback("notify/basicdata", huifuId, merchantOnboard.getUserId(),
                merchantOnboard.getApplyNo(), requestObj, okResult);
        return okResult;
    }

    /**
     * 处理业务开通申请单审核回调
     */
    private Result<String> handleBusiOpenAuditNotify(JSONObject requestObj) {
        log.info("处理业务开通审核回调: {}", requestObj);

        String huifuId = requestObj.getString("huifu_id");
        MerchantOnboard merchantOnboard = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getHuifuId, huifuId)
        );
        if (merchantOnboard == null) {
            log.error("业务开通审核回调：未找到商户记录，huifu_id={}", huifuId);
            Result<String> errorResult = Result.error("商户记录不存在");
            logCallback("notify/busiAudit", huifuId, null, null, requestObj, errorResult);
            return errorResult;
        }

        String subRespCode = requestObj.getString("sub_resp_code");
        String auditStatus = requestObj.getString("audit_status");
        String applyNo = requestObj.getString("apply_no");

        // 保存汇付业务申请单号
        if (StrUtil.isNotBlank(applyNo)) {
            merchantOnboard.setBusiApplyNo(applyNo);
        }

        // P=审核中, Y=审核通过, N=审核拒绝, F=失败, C=拒签
        switch (auditStatus) {
            case "Y":
                merchantOnboard.setBusiOpenStatus("PROCESSING");  // 审核通过，等待各渠道开通
                log.info("业务开通审核通过，等待各渠道开通结果: huifuId={}", huifuId);
                // ===== 补偿逻辑：没有收到渠道开通回调时，主动同步并触发实名认证 =====
                final String syncHuifuId = huifuId;
                asyncExecutor.execute(() -> {
                    try {
                        log.info("业务开通审核通过，补偿触发同步/实名认证: huifuId={}", syncHuifuId);
                        queryAndSyncMerchantBasicdata(syncHuifuId);

                        MerchantOnboard latest = onboardMapper.selectOne(
                            new LambdaQueryWrapper<MerchantOnboard>()
                                .eq(MerchantOnboard::getHuifuId, syncHuifuId)
                        );
                        if (latest == null) {
                            log.warn("补偿同步后未找到商户记录: huifuId={}", syncHuifuId);
                            return;
                        }

                        // 协议已签且渠道待实名(R)才触发实名认证
                        if ("Y".equals(latest.getAgreementStatus())) {
                            if ("R".equals(latest.getWxStatus())) {
                                log.info("补偿尝试触发微信实名认证: huifuId={}", syncHuifuId);
                                Result<String> wxResult = tryTriggerWxRealNameAuth(syncHuifuId, "busiAudit补偿");
                                if (wxResult.getCode() != 200) {
                                    log.info("补偿未实际触发微信实名认证: huifuId={}, message={}", syncHuifuId, wxResult.getMessage());
                                }
                            }
                        } else {
                            log.info("补偿未触发实名认证：协议未签署, huifuId={}", syncHuifuId);
                        }
                    } catch (Exception e) {
                        log.error("业务开通审核补偿流程异常: huifuId={}, error={}", syncHuifuId, e.getMessage(), e);
                    }
                });
                break;
            case "P":
                merchantOnboard.setBusiOpenStatus("AUDITING");
                break;
            case "N":
            case "F":
            case "C":
                merchantOnboard.setBusiOpenStatus("FAILED");
                merchantOnboard.setBusiOpenError(requestObj.getString("audit_desc"));
                log.warn("业务开通审核失败: huifuId={}, auditStatus={}, desc={}",
                    huifuId, auditStatus, requestObj.getString("audit_desc"));
                break;
        }
        merchantOnboard.setUpdateTime(new Date());
        onboardMapper.updateById(merchantOnboard);

        log.info("业务开通审核回调处理完成: huifuId={}, auditStatus={}", huifuId, auditStatus);
        Result<String> okResult = Result.success();
        logCallback("notify/busiAudit", huifuId, merchantOnboard.getUserId(),
                merchantOnboard.getApplyNo(), requestObj, okResult);
        return okResult;
    }

    /**
     * 处理业务开通结果回调（微信/支付宝/银联等渠道开通结果）
     */
    private Result<String> handleBusiOpenResultNotify(JSONObject requestObj) {
        log.info("处理业务开通结果回调: {}", requestObj);

        String huifuId = requestObj.getString("huifu_id");
        String notifyType = requestObj.getString("notify_type");

        // 回调幂等去重：同一个 req_seq_id + notify_type 只处理一次
        String reqSeqId = requestObj.getString("req_seq_id");
        if (StrUtil.isNotBlank(reqSeqId)) {
            String dedupKey = reqSeqId + "_" + notifyType;
            Long previousTime = busiResultProcessedMap.putIfAbsent(dedupKey, System.currentTimeMillis());
            if (previousTime != null) {
                log.info("busiResult 回调重复推送，跳过处理: req_seq_id={}, notify_type={}, huifu_id={}",
                        reqSeqId, notifyType, huifuId);
                return Result.success();
            }
            // 清理过期条目，避免内存泄漏
            long now = System.currentTimeMillis();
            busiResultProcessedMap.entrySet().removeIf(e -> now - e.getValue() > BUSI_RESULT_DEDUP_TTL_MS);
        }

        MerchantOnboard merchantOnboard = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getHuifuId, huifuId)
        );
        if (merchantOnboard == null) {
            log.error("业务开通结果回调：未找到商户记录，huifu_id={}", huifuId);
            Result<String> errorResult = Result.error("商户记录不存在");
            logCallback("notify/busiResult", huifuId, null, null, requestObj, errorResult);
            return errorResult;
        }

        String subRespCode = requestObj.getString("sub_resp_code");
        String channelName = getChannelName(notifyType);
        String regResultList = requestObj.getString("reg_result_list");

        // 解析渠道开通状态
        String channelStatus = "N";  // 默认失败
        if ("00000000".equals(subRespCode)) {
            // 从 reg_result_list 中解析状态
            if (StrUtil.isNotBlank(regResultList)) {
                try {
                    JSONArray resultArray = JSONArray.parseArray(regResultList);
                    if (resultArray != null && !resultArray.isEmpty()) {
                        JSONObject firstResult = resultArray.getJSONObject(0);
                        channelStatus = firstResult.getString("status");  // Y-成功, N-失败
                    }
                } catch (Exception e) {
                    log.warn("解析reg_result_list失败: {}", regResultList, e);
                }
            }
            if (!"Y".equals(channelStatus) && !"N".equals(channelStatus)) {
                channelStatus = "Y";  // 响应码成功但没有明确状态，默认成功
            }
        }

        // 根据 notify_type 更新对应渠道状态
        // 微信和支付宝：回调成功设为 R（待实名认证），实名认证通过后才设为 Y
        // 银联和银行卡：回调成功直接设为 Y
        switch (notifyType) {
            case "W":  // 微信
                if ("Y".equals(channelStatus)) {
                    merchantOnboard.setWxStatus("R");  // 渠道通过，待实名认证
                } else {
                    merchantOnboard.setWxStatus(channelStatus);  // P 或 N
                }
                break;
            case "A":  // 支付宝
                if ("Y".equals(channelStatus)) {
                    merchantOnboard.setAliStatus("R");  // 渠道通过，待实名认证
                } else {
                    merchantOnboard.setAliStatus(channelStatus);  // P 或 N
                }
                break;
            case "U":  // 银联二维码
                // TODO-REVERT: 银联渠道需要有 bank_mer_code 才算真正开通
                // 回调返回Y时暂设为P（处理中），等查询到 bank_mer_code 再设为 Y
                if ("Y".equals(channelStatus)) {
                    merchantOnboard.setUnionStatus("P");
                } else {
                    merchantOnboard.setUnionStatus(channelStatus);  // N 或 P
                }
                break;
            case "B":  // 银行卡/刷卡
                // TODO-REVERT: 银行卡渠道需要有 bank_mer_code 才算真正开通
                // 回调返回Y时暂设为P（处理中），等查询到 bank_mer_code 再设为 Y
                if ("Y".equals(channelStatus)) {
                    merchantOnboard.setBankStatus("P");
                } else {
                    merchantOnboard.setBankStatus(channelStatus);  // N 或 P
                }
                break;
            default:
                log.info("其他渠道开通结果: notifyType={}, status={}", notifyType, channelStatus);
                break;
        }

        // 记录失败原因
        if ("N".equals(channelStatus)) {
            String errorMsg = channelName + "开通失败";
            if (StrUtil.isNotBlank(regResultList)) {
                try {
                    JSONArray resultArray = JSONArray.parseArray(regResultList);
                    if (resultArray != null && !resultArray.isEmpty()) {
                        String statusDesc = resultArray.getJSONObject(0).getString("status_desc");
                        if (StrUtil.isNotBlank(statusDesc)) {
                            errorMsg = channelName + ": " + statusDesc;
                        }
                    }
                } catch (Exception ignored) {}
            }
            String currentError = merchantOnboard.getBusiOpenError();
            merchantOnboard.setBusiOpenError(StrUtil.isNotBlank(currentError) ?
                currentError + "; " + errorMsg : errorMsg);
        }

        // 更新整体状态：检查是否有任何渠道开通成功
        updateOverallBusiStatus(merchantOnboard);

        merchantOnboard.setUpdateTime(new Date());
        onboardMapper.updateById(merchantOnboard);

        // 渠道开通成功后，查询完整商户信息并保存子商户号
        if ("Y".equals(channelStatus)) {
            try {
                log.info("{}渠道开通成功，查询商户完整信息: huifuId={}", channelName, huifuId);
                Result<Map<String, Object>> queryResult = MerUtil.queryMerchantBasicdata(huifuId);
                if (queryResult.getCode() == 200 && queryResult.getData() != null) {
                    Map<String, Object> data = queryResult.getData();

                    // 同步结算银行卡到 user_bank_card 表
                    syncSettlementCardToBankCard(merchantOnboard.getUserId(), huifuId, data);

                    // 根据渠道类型保存对应的子商户号
                    switch (notifyType) {
                        case "W":  // 微信
                            // 有子商户号先保存，但不改状态为Y，仍需实名认证
                            if (hasNotEmptyArray(data, "qry_wx_conf_list")) {
                                String wxSubMerId = extractWxSubMerId(data);
                                merchantOnboard.setWxSubMerId(wxSubMerId);
                                saveChannelAccount(merchantOnboard.getUserId(), "WX", wxSubMerId, data.get("qry_wx_conf_list"));
                                log.info("微信子商户号已保存: huifuId={}, wxSubMerId={}", huifuId, wxSubMerId);
                            }
                            break;
                        case "A":  // 支付宝
                            // 有子商户号先保存，但不改状态为Y，仍需实名认证
                            if (hasNotEmptyArray(data, "qry_ali_conf_list")) {
                                String aliSubMerId = extractAliSubMerId(data);
                                merchantOnboard.setAliSubMerId(aliSubMerId);
                                saveChannelAccount(merchantOnboard.getUserId(), "ALI", aliSubMerId, data.get("qry_ali_conf_list"));
                                log.info("支付宝子商户号已保存: huifuId={}, aliSubMerId={}", huifuId, aliSubMerId);
                            }
                            break;
                        case "U":  // 银联二维码
                            if (hasNotEmptyObject(data, "qry_union_conf")) {
                                String unionMerCode = extractUnionMerCode(data);
                                merchantOnboard.setUnionBankMerCode(unionMerCode);
                                saveChannelAccount(merchantOnboard.getUserId(), "UNION", unionMerCode, data.get("qry_union_conf"));
                                log.info("银联商户号已保存: huifuId={}, unionMerCode={}", huifuId, unionMerCode);
                            }
                            break;
                        case "B":  // 银行卡/刷卡
                            if (hasNotEmptyObject(data, "qry_bank_card_conf")) {
                                String bankMerCode = extractBankMerCode(data);
                                merchantOnboard.setBankCardMerCode(bankMerCode);
                                saveChannelAccount(merchantOnboard.getUserId(), "BANK", bankMerCode, data.get("qry_bank_card_conf"));
                                log.info("银行卡商户号已保存: huifuId={}, bankMerCode={}", huifuId, bankMerCode);
                            }
                            break;
                    }

                    // 检查协议签署状态
                    String agreementStatus = extractAgreementStatus(data);
                    if (StrUtil.isNotBlank(agreementStatus)) {
                        merchantOnboard.setAgreementStatus(agreementStatus);
                    }

                    merchantOnboard.setLastQueryTime(new Date());
                    onboardMapper.updateById(merchantOnboard);

                    // 保存查询结果到 detail 表
                    saveQueryResult(merchantOnboard.getApplyNo(), data);

                    // ===== 协议已签且渠道通过，触发实名认证 =====
                    // 注意：必须在 extractAgreementStatus 之后判断，确保用的是最新的协议状态
                    if ("Y".equals(merchantOnboard.getAgreementStatus())) {
                        if ("W".equals(notifyType) && "R".equals(merchantOnboard.getWxStatus())) {
                            // 重新查数据库获取最新状态，防止并发重复触发
                            MerchantOnboard latest = onboardMapper.selectById(merchantOnboard.getId());
                            String currentApplymentStat = latest != null ? latest.getWxApplymentStat() : null;

                            if (isWxRealnameInProgress(currentApplymentStat)) {
                                log.info("微信实名认证已在进行中，跳过触发: huifuId={}, wxApplymentStat={}",
                                        huifuId, currentApplymentStat);
                            } else {
                                try {
                                    log.info("微信渠道开通成功且协议已签署，尝试触发实名认证: huifuId={}", huifuId);
                                    Result<String> wxResult = tryTriggerWxRealNameAuth(huifuId, "busiResult回调");
                                    if (wxResult.getCode() != 200) {
                                        log.info("微信渠道开通回调未实际触发实名认证: huifuId={}, message={}", huifuId, wxResult.getMessage());
                                    }
                                } catch (Exception e) {
                                    log.error("微信实名认证异常: huifuId={}, error={}", huifuId, e.getMessage(), e);
                                }
                            }
                        } else if ("A".equals(notifyType) && "R".equals(merchantOnboard.getAliStatus())) {
                            try {
                                log.info("支付宝渠道开通成功且协议已签署，调用实名认证: huifuId={}", huifuId);
                                doAliRealNameAuth(huifuId);
                            } catch (Exception e) {
                                log.error("支付宝实名认证异常: huifuId={}, error={}", huifuId, e.getMessage(), e);
                            }
                        }
                    } else {
                        if ("W".equals(notifyType) || "A".equals(notifyType)) {
                            log.info("{}渠道开通成功，但协议尚未签署(agreementStatus={})，等待协议签署后再触发: huifuId={}",
                                    channelName, merchantOnboard.getAgreementStatus(), huifuId);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("业务开通回调：查询商户信息失败, huifuId={}, error={}", huifuId, e.getMessage());
            }
        }

        log.info("{}渠道开通结果: huifuId={}, status={}", channelName, huifuId, channelStatus);
        Result<String> okResult = Result.success();
        logCallback("notify/busiResult", huifuId, merchantOnboard.getUserId(),
                merchantOnboard.getApplyNo(), requestObj, okResult);
        return okResult;
    }

    /**
     * 更新业务开通整体状态
     * R = 渠道通过，待实名认证（微信/支付宝）
     * Y = 完全通过
     */
    private void updateOverallBusiStatus(MerchantOnboard merchantOnboard) {
        // 有任何一个渠道完全开通成功(Y)或渠道通过待实名(R)，整体状态就是成功/处理中
        boolean hasFullSuccess = "Y".equals(merchantOnboard.getWxStatus()) ||
            "Y".equals(merchantOnboard.getAliStatus()) ||
            "Y".equals(merchantOnboard.getUnionStatus()) ||
            "Y".equals(merchantOnboard.getBankStatus());
        boolean hasRealnamePending = "R".equals(merchantOnboard.getWxStatus()) ||
            "R".equals(merchantOnboard.getAliStatus());

        if (hasFullSuccess) {
            merchantOnboard.setBusiOpenStatus("SUCCESS");
        } else if (hasRealnamePending) {
            merchantOnboard.setBusiOpenStatus("SUCCESS");  // 渠道已通过，算成功
        }
    }

    /**
     * 处理电子协议签署回调
     */
    private Result<String> handleAgreementSignNotify(JSONObject requestObj) {
        log.info("处理电子协议签署回调: {}", requestObj);

        String huifuId = requestObj.getString("huifu_id");
        MerchantOnboard merchantOnboard = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getHuifuId, huifuId)
        );
        if (merchantOnboard == null) {
            log.error("电子协议签署回调：未找到商户记录，huifu_id={}", huifuId);
            Result<String> errorResult = Result.error("商户记录不存在");
            logCallback("notify/agreement", huifuId, null, null, requestObj, errorResult);
            return errorResult;
        }

        // 解析协议签署信息
        String agreementInfoList = requestObj.getString("agreement_info_list");
        log.info("电子协议签署信息: huifuId={}, agreementInfoList={}", huifuId, agreementInfoList);

        // 更新协议签署状态
        if (StrUtil.isNotBlank(agreementInfoList)) {
            try {
                JSONArray agreements = JSONArray.parseArray(agreementInfoList);
                if (agreements != null && !agreements.isEmpty()) {
                    JSONObject firstAgreement = agreements.getJSONObject(0);
                    String signStatus = firstAgreement.getString("sign_status");
                    merchantOnboard.setAgreementStatus(signStatus);  // Y-已签署
                }
            } catch (Exception e) {
                log.warn("解析协议信息失败: {}", agreementInfoList, e);
                merchantOnboard.setAgreementStatus("Y");  // 默认已签署
            }
        }

        merchantOnboard.setUpdateTime(new Date());
        onboardMapper.updateById(merchantOnboard);

        // ===== 协议签署成功后，检查是否有渠道需要实名认证 =====
        if ("Y".equals(merchantOnboard.getAgreementStatus())) {
            // 重新从DB读取，获取最新的渠道状态（防止与渠道回调并发时读到旧值）
            MerchantOnboard latest = onboardMapper.selectOne(
                new LambdaQueryWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getHuifuId, huifuId)
            );
            if (latest != null) {
                // 微信渠道：R=渠道已通过，待实名认证
                if ("R".equals(latest.getWxStatus())) {
                    try {
                        log.info("协议签署完成，尝试触发微信实名认证: huifuId={}", huifuId);
                        Result<String> wxResult = tryTriggerWxRealNameAuth(huifuId, "agreement回调");
                        if (wxResult.getCode() != 200) {
                            log.info("协议签署回调未实际触发微信实名认证: huifuId={}, message={}", huifuId, wxResult.getMessage());
                        }
                    } catch (Exception e) {
                        log.error("协议签署后微信实名认证异常: huifuId={}, error={}", huifuId, e.getMessage(), e);
                    }
                }
                // 支付宝渠道
                if ("R".equals(latest.getAliStatus())) {
                    try {
                        log.info("协议签署完成，自动触发支付宝实名认证: huifuId={}", huifuId);
                        Result<String> aliResult = doAliRealNameAuth(huifuId);
                        if (aliResult.getCode() != 200) {
                            log.warn("协议签署后支付宝实名认证失败: {}", aliResult.getMessage());
                        }
                    } catch (Exception e) {
                        log.error("协议签署后支付宝实名认证异常: huifuId={}, error={}", huifuId, e.getMessage(), e);
                    }
                }
            }
        }

        log.info("电子协议签署回调处理完成: huifuId={}, agreementStatus={}",
            huifuId, merchantOnboard.getAgreementStatus());
        Result<String> okResult = Result.success();
        logCallback("notify/agreement", huifuId, merchantOnboard.getUserId(),
                merchantOnboard.getApplyNo(), requestObj, okResult);
        return okResult;
    }

    /**
     * 获取渠道名称
     */
    private String getChannelName(String notifyType) {
        switch (notifyType) {
            case "W": return "微信";
            case "A": return "支付宝";
            case "U": return "银联二维码";
            case "B": return "刷卡";
            case "E": return "全域资金管理";
            case "J": return "大额转账备付金";
            case "I": return "大额转账银行";
            default: return "未知渠道(" + notifyType + ")";
        }
    }

    /**
     * 从payload中获取字段值，兼容驼峰和下划线两种格式
     */
    private String getPayloadString(JSONObject payload, String camelCase, String snakeCase) {
        String value = payload.getString(camelCase);
        if (StrUtil.isBlank(value)) {
            value = payload.getString(snakeCase);
        }
        return value;
    }

    /**
     * 将图片URL转换为本地文件路径（仅用于微信实名认证）
     * URL格式: http://xxx/api/files/pictures/2026/01/28/xxx.jpg
     * 转换为: {uploadPath}/pictures/2026/01/28/xxx.jpg
     */
    private String convertUrlToLocalPath(String url) {
        if (StrUtil.isBlank(url)) {
            return url;
        }
        // 如果已经是本地路径，直接返回
        if (url.startsWith("/") && !url.startsWith("/api/")) {
            return url;
        }
        // 处理 http://xxx/api/files/xxx 格式的URL
        if (url.contains("/api/files/")) {
            int index = url.indexOf("/api/files/");
            String relativePath = url.substring(index + "/api/files".length()); // 保留开头的 /
            String uploadPath = localFileConfig.getUploadPath();
            // 如果是相对路径，转换为绝对路径
            if (uploadPath.startsWith("./")) {
                uploadPath = System.getProperty("user.dir") + uploadPath.substring(1);
            }
            String localPath = uploadPath + relativePath;
            log.info("URL转本地路径: {} -> {}", url, localPath);
            return localPath;
        }
        return url;
    }

    /**
     * 压缩图片（仅当文件大于2MB时压缩）
     * @param filePath 原始图片路径
     * @return 压缩后的图片路径（可能是临时文件），如果不需要压缩则返回原路径
     */
    private String compressImageIfNeeded(String filePath) {
        if (StrUtil.isBlank(filePath)) {
            return filePath;
        }

        File file = new File(filePath);
        if (!file.exists() || !file.isFile()) {
            log.warn("压缩图片失败：文件不存在 {}", filePath);
            return filePath;
        }

        // 文件大小阈值：2MB
        long maxSize = 2 * 1024 * 1024;
        if (file.length() <= maxSize) {
            log.info("图片大小 {}KB，无需压缩: {}", file.length() / 1024, filePath);
            return filePath;
        }

        log.info("图片大小 {}KB，需要压缩: {}", file.length() / 1024, filePath);

        try {
            // 获取文件扩展名
            String fileName = file.getName().toLowerCase();
            String formatName = "jpg";
            if (fileName.endsWith(".png")) {
                formatName = "png";
            } else if (fileName.endsWith(".bmp")) {
                formatName = "bmp";
            }

            // 读取图片
            BufferedImage image = ImageIO.read(file);
            if (image == null) {
                log.warn("无法读取图片: {}", filePath);
                return filePath;
            }

            // 创建临时文件
            File tempFile = File.createTempFile("compressed_", "." + formatName);
            tempFile.deleteOnExit();

            if ("jpg".equals(formatName) || "jpeg".equals(formatName)) {
                // JPEG 使用质量压缩
                Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
                if (!writers.hasNext()) {
                    log.warn("找不到JPEG编码器");
                    return filePath;
                }
                ImageWriter writer = writers.next();

                try (ImageOutputStream ios = ImageIO.createImageOutputStream(tempFile)) {
                    writer.setOutput(ios);
                    ImageWriteParam param = writer.getDefaultWriteParam();
                    param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                    param.setCompressionQuality(0.7f);  // 70% 质量
                    writer.write(null, new IIOImage(image, null, null), param);
                }
                writer.dispose();
            } else {
                // PNG/BMP 直接写入（PNG本身是无损的，主要靠缩小尺寸）
                ImageIO.write(image, formatName, tempFile);
            }

            log.info("图片压缩完成: {} -> {}, 原大小 {}KB, 新大小 {}KB",
                    filePath, tempFile.getAbsolutePath(),
                    file.length() / 1024, tempFile.length() / 1024);

            return tempFile.getAbsolutePath();

        } catch (Exception e) {
            log.error("压缩图片异常: {}", filePath, e);
            return filePath;
        }
    }

    private String fmt(Date date) {
        if (date == null) return null;
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(date);
    }

    @Override
    public Result<Map<String, Object>> queryApplyStatus(String type) {
        // 获取当前登录用户ID
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        // 根据 userId 和 type 查询商户记录
        MerchantOnboard merchantOnboard = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getUserId, userId)
                .eq(MerchantOnboard::getMerchantType, type.toUpperCase())
        );
        if (merchantOnboard == null) {
            return Result.error("申请单不存在");
        }

        String huifuId = merchantOnboard.getHuifuId();
        if (StrUtil.isBlank(huifuId)) {
            return Result.error("商户huifuId不存在");
        }

        // 从 detail 的 resultJson 中提取汇付返回的 apply_no
        MerchantOnboardDetail detail = detailMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboardDetail>()
                .eq(MerchantOnboardDetail::getApplyNo, merchantOnboard.getApplyNo())
                .orderByDesc(MerchantOnboardDetail::getVersion)
                .last("limit 1")
        );
        if (detail == null || StrUtil.isBlank(detail.getResultJson())) {
            return Result.error("未找到进件结果数据");
        }

        // TODO-REVERT: 优先从数据库huifu_apply_no字段获取（个人商户API不返回apply_no，已在保存时用reqSeqId替代）
        String huifuApplyNo = merchantOnboard.getHuifuApplyNo();
        if (StrUtil.isBlank(huifuApplyNo)) {
            // 兼容老数据：从result_json中获取
            JSONObject resultJson = JSONObject.parseObject(detail.getResultJson());
            huifuApplyNo = resultJson.getString("apply_no");
        }
        if (StrUtil.isBlank(huifuApplyNo)) {
            return Result.error("未找到汇付申请单号");
        }

        // 调用汇付接口查询申请单状态
        Result<Map<String, Object>> result = MerUtil.queryApplyStatus(huifuApplyNo, huifuId);

        // 如果查询成功，同步更新本地状态
        if (result.getCode() == 200 && result.getData() != null) {
            Map<String, Object> data = result.getData();
            String applyStatus = StrUtil.toString(data.get("apply_status"));
            String applyReason = StrUtil.toString(data.get("apply_reason"));

            // 根据汇付状态更新本地状态
            // Y=审核通过, P=审核中, N=审核拒绝, F=系统处理失败
            if ("Y".equals(applyStatus)) {
                merchantOnboard.setStatus(MerchantOnboardStateMachineService.STATUS_APPROVED);
            } else if ("N".equals(applyStatus) || "F".equals(applyStatus)) {
                merchantOnboard.setStatus(MerchantOnboardStateMachineService.STATUS_REJECTED);
                merchantOnboard.setRejectReason(applyReason);
            }
            // P=审核中，保持当前状态不变

            if (StrUtil.isNotBlank(applyReason)) {
                merchantOnboard.setReviewComment(applyReason);
            }
            merchantOnboard.setUpdateTime(new Date());
            onboardMapper.updateById(merchantOnboard);
        }

        return result;
    }

    // ==================== 商户状态轮询 ====================

    /**
     * 轮询进件状态
     * @param huifuId 汇付客户ID
     * @param applyNo 本地申请单号
     */
    private void pollOnboardStatus(String huifuId, String applyNo) {
        log.info("开始轮询进件状态: huifuId={}, applyNo={}", huifuId, applyNo);
        int maxAttempts = 5;
        int delaySeconds = 2;

        for (int i = 0; i < maxAttempts; i++) {
            try {
                Thread.sleep(delaySeconds * 1000L);

                // 先检查本地状态是否已被回调更新
                MerchantOnboard merchant = onboardMapper.selectOne(
                    new LambdaQueryWrapper<MerchantOnboard>()
                        .eq(MerchantOnboard::getHuifuId, huifuId)
                );
                if (merchant == null) {
                    log.warn("商户记录不存在，停止轮询: huifuId={}", huifuId);
                    break;
                }
                // 如果状态已不是SUBMITTED或PENDING，说明已通过回调更新
                if (!MerchantOnboardStateMachineService.STATUS_SUBMITTED.equals(merchant.getStatus()) &&
                    !MerchantOnboardStateMachineService.STATUS_PENDING.equals(merchant.getStatus())) {
                    log.info("进件状态已更新(可能是回调)，停止轮询: huifuId={}, status={}", huifuId, merchant.getStatus());
                    break;
                }

                // 调用汇付查询API
                Result<Map<String, Object>> result = MerUtil.queryMerchantBasicdata(huifuId);
                if (result.getCode() != 200) {
                    log.warn("查询失败，继续轮询: huifuId={}, attempt={}/{}", huifuId, i + 1, maxAttempts);
                    continue;
                }

                // 检查并更新状态
                boolean statusChanged = updateOnboardStatusFromQuery(merchant, applyNo, result.getData());
                if (statusChanged) {
                    log.info("进件状态已变化，停止轮询: huifuId={}", huifuId);
                    break;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("轮询被中断: huifuId={}", huifuId);
                break;
            } catch (Exception e) {
                log.error("轮询异常: huifuId={}, attempt={}", huifuId, i + 1, e);
            }
        }
        log.info("进件状态轮询结束: huifuId={}, applyNo={}", huifuId, applyNo);
    }

    /**
     * 轮询业务开通状态
     * @param huifuId 汇付客户ID
     * @param applyNo 本地申请单号
     */
    private void pollBusiOpenStatus(String huifuId, String applyNo) {
        log.info("开始轮询业务开通状态: huifuId={}, applyNo={}", huifuId, applyNo);
        int maxAttempts = 5;
        int delaySeconds = 2;

        for (int i = 0; i < maxAttempts; i++) {
            try {
                Thread.sleep(delaySeconds * 1000L);

                MerchantOnboard merchant = onboardMapper.selectOne(
                    new LambdaQueryWrapper<MerchantOnboard>()
                        .eq(MerchantOnboard::getHuifuId, huifuId)
                );
                if (merchant == null) {
                    log.warn("商户记录不存在，停止轮询: huifuId={}", huifuId);
                    break;
                }

                // 如果业务开通状态已是SUCCESS或FAILED，停止轮询
                if ("SUCCESS".equals(merchant.getBusiOpenStatus()) ||
                    "FAILED".equals(merchant.getBusiOpenStatus())) {
                    log.info("业务开通已完成，停止轮询: huifuId={}, status={}", huifuId, merchant.getBusiOpenStatus());
                    break;
                }

                // 调用汇付查询API
                Result<Map<String, Object>> result = MerUtil.queryMerchantBasicdata(huifuId);
                if (result.getCode() != 200) {
                    log.warn("查询失败，继续轮询: huifuId={}, attempt={}/{}", huifuId, i + 1, maxAttempts);
                    continue;
                }

                // 检查并更新状态
                boolean statusChanged = updateBusiOpenStatusFromQuery(merchant, applyNo, result.getData());
                if (statusChanged) {
                    log.info("业务开通状态已变化，停止轮询: huifuId={}", huifuId);
                    break;
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("轮询被中断: huifuId={}", huifuId);
                break;
            } catch (Exception e) {
                log.error("轮询异常: huifuId={}, attempt={}", huifuId, i + 1, e);
            }
        }
        log.info("业务开通状态轮询结束: huifuId={}, applyNo={}", huifuId, applyNo);
    }

    /**
     * 根据查询结果更新进件状态
     */
    private boolean updateOnboardStatusFromQuery(MerchantOnboard merchant, String applyNo, Map<String, Object> queryResult) {
        String merStat = StrUtil.toString(queryResult.get("mer_stat"));

        // 如果有mer_stat，说明商户已创建成功
        if (StrUtil.isNotBlank(merStat)) {
            merchant.setStatus(MerchantOnboardStateMachineService.STATUS_APPROVED);
            merchant.setMerStat(merStat);
            merchant.setReviewComment("审核通过");
            merchant.setLastQueryTime(new Date());
            merchant.setUpdateTime(new Date());
            onboardMapper.updateById(merchant);

            // 保存查询结果到detail表
            saveQueryResult(applyNo, queryResult);

            // 审核通过后自动触发业务开通
            try {
                log.info("轮询检测进件审核通过，自动触发业务开通: applyNo={}, huifuId={}",
                    applyNo, merchant.getHuifuId());
                Result<String> busiResult = openMerchantBusi(merchant.getUserId(), merchant.getHuifuId(), null);
                if (busiResult.getCode() != 200) {
                    log.warn("自动业务开通失败: {}", busiResult.getMessage());
                }
            } catch (Exception e) {
                log.error("自动业务开通异常: applyNo={}, error={}",
                    applyNo, e.getMessage(), e);
                // 业务开通失败不影响轮询结果，后续可手动开通
            }

            return true;
        }

        return false;
    }

    /**
     * 根据查询结果更新业务开通状态
     */
    private boolean updateBusiOpenStatusFromQuery(MerchantOnboard merchant, String applyNo, Map<String, Object> queryResult) {
        boolean updated = false;

        String agreementStatus = extractAgreementStatus(queryResult);
        if (StrUtil.isNotBlank(agreementStatus) && !agreementStatus.equals(merchant.getAgreementStatus())) {
            merchant.setAgreementStatus(agreementStatus);
            updated = true;
        }
        String effectiveAgreementStatus = StrUtil.isNotBlank(agreementStatus) ? agreementStatus : merchant.getAgreementStatus();
        boolean agreementSigned = isAgreementSignedStatus(effectiveAgreementStatus);

        if (!agreementSigned) {
            log.info("协议未签署，跳过渠道状态同步: applyNo={}, huifuId={}, agreementStatus={}",
                    applyNo, merchant.getHuifuId(), effectiveAgreementStatus);
        }

        // 检查微信
        if (agreementSigned && hasNotEmptyArray(queryResult, "qry_wx_conf_list")) {
            if (!"Y".equals(merchant.getWxStatus()) && !"R".equals(merchant.getWxStatus())) {
                merchant.setWxStatus("R");  // 渠道已注册，待实名认证
                String wxSubMerId = extractWxSubMerId(queryResult);
                merchant.setWxSubMerId(wxSubMerId);
                saveChannelAccount(merchant.getUserId(), "WX", wxSubMerId, queryResult.get("qry_wx_conf_list"));
                updated = true;
            }
        }

        // 检查支付宝
        if (agreementSigned && hasNotEmptyArray(queryResult, "qry_ali_conf_list")) {
            if (!"Y".equals(merchant.getAliStatus()) && !"R".equals(merchant.getAliStatus())) {
                merchant.setAliStatus("R");  // 渠道已注册，待实名认证
                String aliSubMerId = extractAliSubMerId(queryResult);
                merchant.setAliSubMerId(aliSubMerId);
                saveChannelAccount(merchant.getUserId(), "ALI", aliSubMerId, queryResult.get("qry_ali_conf_list"));
                updated = true;
            }
        }

        // 检查银联（只有 bank_mer_code 有值才算开通）
        String unionMerCode = extractUnionMerCode(queryResult);
        if (agreementSigned && StrUtil.isNotBlank(unionMerCode)) {
            if (!"Y".equals(merchant.getUnionStatus())) {
                merchant.setUnionStatus("Y");
                merchant.setUnionBankMerCode(unionMerCode);
                saveChannelAccount(merchant.getUserId(), "UNION", unionMerCode, queryResult.get("qry_union_conf"));
                updated = true;
            }
        }

        // 检查银行卡（只有 bank_mer_code 有值才算开通）
        String bankMerCode = extractBankMerCode(queryResult);
        if (agreementSigned && StrUtil.isNotBlank(bankMerCode)) {
            if (!"Y".equals(merchant.getBankStatus())) {
                merchant.setBankStatus("Y");
                merchant.setBankCardMerCode(bankMerCode);
                saveChannelAccount(merchant.getUserId(), "BANK", bankMerCode, queryResult.get("qry_bank_card_conf"));
                updated = true;
            }
        }

        // 更新整体业务开通状态（Y=完全开通，R=渠道已注册待实名，都算业务开通成功）
        if (agreementSigned && ("Y".equals(merchant.getWxStatus()) || "R".equals(merchant.getWxStatus()) ||
            "Y".equals(merchant.getAliStatus()) || "R".equals(merchant.getAliStatus()) ||
            "Y".equals(merchant.getUnionStatus()) || "Y".equals(merchant.getBankStatus()))) {
            if (!"SUCCESS".equals(merchant.getBusiOpenStatus())) {
                merchant.setBusiOpenStatus("SUCCESS");
                updated = true;
            }
        }

        if (updated) {
            merchant.setLastQueryTime(new Date());
            merchant.setUpdateTime(new Date());
            onboardMapper.updateById(merchant);

            // 保存查询结果
            saveQueryResult(applyNo, queryResult);

            // 业务开通成功后自动调用微信实名认证
            if (agreementSigned && "SUCCESS".equals(merchant.getBusiOpenStatus())) {
                try {
                    log.info("业务开通成功，自动触发微信实名认证: huifuId={}", merchant.getHuifuId());
                    Result<String> wxAuthResult = tryTriggerWxRealNameAuth(merchant.getHuifuId(), "querySync");
                    if (wxAuthResult.getCode() != 200) {
                        log.info("查询链路未实际触发微信实名认证: huifuId={}, message={}", merchant.getHuifuId(), wxAuthResult.getMessage());
                    } else {
                        log.info("查询链路已触发微信实名认证: huifuId={}", merchant.getHuifuId());
                    }
                } catch (Exception e) {
                    log.error("自动微信实名认证异常: huifuId={}, error={}", merchant.getHuifuId(), e.getMessage(), e);
                }
            }
        }

        return updated;
    }

    /**
     * 保存查询结果到detail表
     */
    private void saveQueryResult(String applyNo, Map<String, Object> queryResult) {
        MerchantOnboardDetail detail = detailMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboardDetail>()
                .eq(MerchantOnboardDetail::getApplyNo, applyNo)
                .orderByDesc(MerchantOnboardDetail::getVersion)
                .last("limit 1")
        );
        if (detail != null) {
            detail.setQueryResultJson(JSON.toJSONString(queryResult));
            detail.setQueryTime(new Date());
            detailMapper.updateById(detail);
        }
    }

    /**
     * 保存渠道商户账号信息
     */
    private void saveChannelAccount(Long userId, String channel, String merchantNo, Object configData) {
        if (StrUtil.isBlank(merchantNo)) return;

        MerchantAccount account = accountMapper.selectOne(
            new LambdaQueryWrapper<MerchantAccount>()
                .eq(MerchantAccount::getUserId, userId)
                .eq(MerchantAccount::getChannel, channel)
        );

        if (account == null) {
            account = new MerchantAccount();
            account.setUserId(userId);
            account.setChannel(channel);
            account.setMerchantNo(merchantNo);
            account.setConfigJson(JSON.toJSONString(configData));
            account.setStatus(1);
            account.setCreateTime(new Date());
            account.setUpdateTime(new Date());
            accountMapper.insert(account);
        } else {
            account.setMerchantNo(merchantNo);
            account.setConfigJson(JSON.toJSONString(configData));
            account.setUpdateTime(new Date());
            accountMapper.updateById(account);
        }
    }

    /**
     * 检查Map中指定key的数组是否非空
     */
    private boolean hasNotEmptyArray(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) return false;
        if (value instanceof List) {
            return !((List<?>) value).isEmpty();
        }
        if (value instanceof String) {
            String str = (String) value;
            if (StrUtil.isBlank(str)) return false;
            try {
                JSONArray arr = JSONArray.parseArray(str);
                return arr != null && !arr.isEmpty();
            } catch (Exception e) {
                return false;
            }
        }
        return false;
    }

    /**
     * 检查Map中指定key的对象是否非空
     */
    private boolean hasNotEmptyObject(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) return false;
        if (value instanceof Map) {
            return !((Map<?, ?>) value).isEmpty();
        }
        if (value instanceof String) {
            String str = (String) value;
            if (StrUtil.isBlank(str)) return false;
            try {
                JSONObject obj = JSONObject.parseObject(str);
                return obj != null && !obj.isEmpty();
            } catch (Exception e) {
                return false;
            }
        }
        return false;
    }

    /**
     * 提取微信子商户号
     */
    private String extractWxSubMerId(Map<String, Object> queryResult) {
        try {
            Object wxConfList = queryResult.get("qry_wx_conf_list");
            JSONArray arr;
            if (wxConfList instanceof String) {
                arr = JSONArray.parseArray((String) wxConfList);
            } else if (wxConfList instanceof List) {
                arr = JSONArray.parseArray(JSON.toJSONString(wxConfList));
            } else {
                return null;
            }
            if (arr != null && !arr.isEmpty()) {
                JSONObject wxConf = arr.getJSONObject(0);
                JSONArray wxMerInfos = wxConf.getJSONArray("wx_mer_infos");
                if (wxMerInfos != null && !wxMerInfos.isEmpty()) {
                    return wxMerInfos.getJSONObject(0).getString("sub_mer_id");
                }
            }
        } catch (Exception e) {
            log.warn("提取微信子商户号失败", e);
        }
        return null;
    }

    /**
     * 提取支付宝子商户号
     */
    private String extractAliSubMerId(Map<String, Object> queryResult) {
        try {
            Object aliConfList = queryResult.get("qry_ali_conf_list");
            JSONArray arr;
            if (aliConfList instanceof String) {
                arr = JSONArray.parseArray((String) aliConfList);
            } else if (aliConfList instanceof List) {
                arr = JSONArray.parseArray(JSON.toJSONString(aliConfList));
            } else {
                return null;
            }
            if (arr != null && !arr.isEmpty()) {
                JSONObject aliConf = arr.getJSONObject(0);
                JSONArray aliMerInfos = aliConf.getJSONArray("ali_mer_infos");
                if (aliMerInfos != null && !aliMerInfos.isEmpty()) {
                    return aliMerInfos.getJSONObject(0).getString("sub_mer_id");
                }
            }
        } catch (Exception e) {
            log.warn("提取支付宝子商户号失败", e);
        }
        return null;
    }

    /**
     * 提取银联商户号
     */
    private String extractUnionMerCode(Map<String, Object> queryResult) {
        try {
            Object unionConf = queryResult.get("qry_union_conf");
            JSONObject obj;
            if (unionConf instanceof String) {
                obj = JSONObject.parseObject((String) unionConf);
            } else if (unionConf instanceof Map) {
                obj = new JSONObject((Map<String, Object>) unionConf);
            } else {
                return null;
            }
            if (obj != null) {
                return obj.getString("bank_mer_code");
            }
        } catch (Exception e) {
            log.warn("提取银联商户号失败", e);
        }
        return null;
    }

    /**
     * 提取银行卡商户号
     */
    private String extractBankMerCode(Map<String, Object> queryResult) {
        try {
            Object bankCardConf = queryResult.get("qry_bank_card_conf");
            JSONObject obj;
            if (bankCardConf instanceof String) {
                obj = JSONObject.parseObject((String) bankCardConf);
            } else if (bankCardConf instanceof Map) {
                obj = new JSONObject((Map<String, Object>) bankCardConf);
            } else {
                return null;
            }
            if (obj != null) {
                return obj.getString("bank_mer_code");
            }
        } catch (Exception e) {
            log.warn("提取银行卡商户号失败", e);
        }
        return null;
    }

    /**
     * 提取协议签署状态
     */
    private String extractAgreementStatus(Map<String, Object> queryResult) {
        try {
            Object agreementInfoList = queryResult.get("agreement_info_list");
            JSONArray arr;
            if (agreementInfoList instanceof String) {
                arr = JSONArray.parseArray((String) agreementInfoList);
            } else if (agreementInfoList instanceof List) {
                arr = JSONArray.parseArray(JSON.toJSONString(agreementInfoList));
            } else {
                return null;
            }
            if (arr != null && !arr.isEmpty()) {
                for (int i = 0; i < arr.size(); i++) {
                    JSONObject agreement = arr.getJSONObject(i);
                    String conStat = agreement.getString("con_stat");
                    // con_stat=5 表示协议签署完成
                    if ("5".equals(conStat)) {
                        return "Y";
                    }
                }
            }
        } catch (Exception e) {
            log.warn("提取协议签署状态失败", e);
        }
        return null;
    }

    // ==================== 实名认证配置 ====================

    /**
     * 构建微信实名认证信息
     */
    private JSONObject buildWxRealNameInfo(MerchantOnboard merchantOnboard, JSONObject payload) {
        JSONObject realNameInfo = new JSONObject();
        String merchantType = merchantOnboard.getMerchantType();

        if ("ENTERPRISE".equals(merchantType)) {
            // 企业：使用法人信息
            realNameInfo.put("contact_type", "LEGAL");
            realNameInfo.put("cert_type", "CERTIFICATE_TYPE_2389");
        } else if ("INDIVIDUAL".equals(merchantType)) {
            // 个体户：使用法人信息
            realNameInfo.put("contact_type", "LEGAL");
            realNameInfo.put("micro_biz_type", "MICRO_TYPE_STORE");
        } else if ("PERSONAL".equals(merchantType)) {
            // 个人：使用签约人信息
            realNameInfo.put("contact_type", "LEGAL");
            realNameInfo.put("micro_biz_type", "MICRO_TYPE_STORE");

            if (payload != null) {
                // 填写签约人信息
                String name = getPayloadString(payload, "legalName", "legal_name");
                if (StrUtil.isBlank(name)) {
                    name = getPayloadString(payload, "regName", "reg_name");
                }
                realNameInfo.put("name", name);

                String mobile = getPayloadString(payload, "legalMobileNo", "legal_mobile_no");
                if (StrUtil.isBlank(mobile)) {
                    mobile = getPayloadString(payload, "contactMobileNo", "contact_mobile_no");
                }
                realNameInfo.put("mobile", mobile);

                realNameInfo.put("contact_id_doc_type", "00");
                realNameInfo.put("id_card_number", getPayloadString(payload, "legalCertNo", "legal_cert_no"));

                // 证件有效期（格式转换：yyyyMMdd -> yyyy-MM-dd）
                String beginDate = getPayloadString(payload, "legalCertBeginDate", "legal_cert_begin_date");
                realNameInfo.put("contact_period_begin", formatDateForWx(beginDate));

                String validityType = getPayloadString(payload, "legalCertValidityType", "legal_cert_validity_type");
                if ("1".equals(validityType)) {
                    realNameInfo.put("contact_period_end", "长期");
                } else {
                    String endDate = getPayloadString(payload, "legalCertEndDate", "legal_cert_end_date");
                    realNameInfo.put("contact_period_end", formatDateForWx(endDate));
                }
            }
        }

        log.info("构建微信实名认证信息: merchantType={}, realNameInfo={}", merchantType, realNameInfo.toJSONString());
        return realNameInfo;
    }

    /**
     * 构建支付宝实名认证信息
     */
    private JSONObject buildAliRealNameInfo(MerchantOnboard merchantOnboard, JSONObject payload) {
        JSONObject realNameInfo = new JSONObject();
        String merchantType = merchantOnboard.getMerchantType();

        realNameInfo.put("finance_institution_flag", "false");

        if ("ENTERPRISE".equals(merchantType)) {
            // 企业：使用法人信息
            realNameInfo.put("cert_type", "CERTIFICATE_TYPE_2389");
        } else if ("INDIVIDUAL".equals(merchantType)) {
            // 个体户：使用经营者信息
            realNameInfo.put("micro_biz_type", "MICRO_TYPE_STORE");
        } else if ("PERSONAL".equals(merchantType)) {
            // 个人：使用签约人信息
            realNameInfo.put("micro_biz_type", "MICRO_TYPE_STORE");

            if (payload != null) {
                // 构建联系人信息
                JSONObject contactPersonInfo = new JSONObject();

                String name = getPayloadString(payload, "legalName", "legal_name");
                if (StrUtil.isBlank(name)) {
                    name = getPayloadString(payload, "regName", "reg_name");
                }
                contactPersonInfo.put("name", name);

                String mobile = getPayloadString(payload, "legalMobileNo", "legal_mobile_no");
                if (StrUtil.isBlank(mobile)) {
                    mobile = getPayloadString(payload, "contactMobileNo", "contact_mobile_no");
                }
                contactPersonInfo.put("mobile", mobile);

                contactPersonInfo.put("cert_type", "00");
                contactPersonInfo.put("cert_no", getPayloadString(payload, "legalCertNo", "legal_cert_no"));
                contactPersonInfo.put("cert_begin_date", getPayloadString(payload, "legalCertBeginDate", "legal_cert_begin_date"));

                String validityType = getPayloadString(payload, "legalCertValidityType", "legal_cert_validity_type");
                if ("1".equals(validityType)) {
                    contactPersonInfo.put("cert_end_date", "长期");
                } else {
                    contactPersonInfo.put("cert_end_date", getPayloadString(payload, "legalCertEndDate", "legal_cert_end_date"));
                }

                realNameInfo.put("contact_person_info", contactPersonInfo);
            }
        }

        log.info("构建支付宝实名认证信息: merchantType={}, realNameInfo={}", merchantType, realNameInfo.toJSONString());
        return realNameInfo;
    }

    /**
     * 日期格式转换：yyyyMMdd -> yyyy-MM-dd（微信要求）
     */
    private String formatDateForWx(String date) {
        if (StrUtil.isBlank(date) || date.length() != 8) {
            return date;
        }
        return date.substring(0, 4) + "-" + date.substring(4, 6) + "-" + date.substring(6, 8);
    }

    // ==================== 微信实名认证接口 ====================

    /**
     * 尝试触发微信实名认证（自动触发链路统一入口）
     * 通过数据库 CAS 抢占触发权，避免多个回调/补偿并发重复发起
     */
    private Result<String> tryTriggerWxRealNameAuth(String huifuId, String source) {
        int affected = onboardMapper.update(null,
            new LambdaUpdateWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getHuifuId, huifuId)
                .eq(MerchantOnboard::getAgreementStatus, "Y")
                .eq(MerchantOnboard::getWxStatus, "R")
                .and(w -> w
                    .isNull(MerchantOnboard::getWxApplymentStat)
                    .or().eq(MerchantOnboard::getWxApplymentStat, "")
                    .or().eq(MerchantOnboard::getWxApplymentStat, "APPLYMENT_STATE_NOAPPLY")
                    .or().eq(MerchantOnboard::getWxApplymentStat, "APPLYMENT_STATE_EDITTING")
                )
                .set(MerchantOnboard::getWxApplymentStat, "TRIGGERING")
                .set(MerchantOnboard::getUpdateTime, new Date())
        );

        if (affected == 0) {
            log.info("微信实名认证跳过（已被其他流程触发或条件不满足）: huifuId={}, source={}", huifuId, source);
            return Result.error("已被其他流程触发或条件不满足");
        }

        try {
            log.info("微信实名认证抢占成功，开始触发: huifuId={}, source={}", huifuId, source);
            Result<String> result = doWxRealNameAuth(huifuId);
            if (result.getCode() != 200) {
                MerchantOnboard latest = onboardMapper.selectOne(
                    new LambdaQueryWrapper<MerchantOnboard>()
                        .eq(MerchantOnboard::getHuifuId, huifuId)
                        .select(MerchantOnboard::getId, MerchantOnboard::getWxApplymentStat)
                );
                if (latest != null && "TRIGGERING".equals(latest.getWxApplymentStat())) {
                    log.warn("微信实名认证失败后状态仍为TRIGGERING，执行兜底恢复: huifuId={}, source={}", huifuId, source);
                    onboardMapper.update(null,
                        new LambdaUpdateWrapper<MerchantOnboard>()
                            .eq(MerchantOnboard::getId, latest.getId())
                            .eq(MerchantOnboard::getWxApplymentStat, "TRIGGERING")
                            .set(MerchantOnboard::getWxApplymentStat, null)
                            .set(MerchantOnboard::getUpdateTime, new Date())
                    );
                }
            }
            return result;
        } catch (Exception e) {
            log.error("微信实名认证异常: huifuId={}, source={}, error={}", huifuId, source, e.getMessage(), e);
            onboardMapper.update(null,
                new LambdaUpdateWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getHuifuId, huifuId)
                    .eq(MerchantOnboard::getWxApplymentStat, "TRIGGERING")
                    .set(MerchantOnboard::getWxApplymentStat, null)
                    .set(MerchantOnboard::getUpdateTime, new Date())
            );
            return Result.error("微信实名认证触发异常: " + e.getMessage());
        }
    }

    /**
     * 执行微信实名认证（核心方法）
     * 回调接口和独立接口都调用此方法，保持逻辑唯一性
     *
     * @param huifuId 汇付客户ID
     * @return 结果
     */
    private Result<String> doWxRealNameAuth(String huifuId) {
        // 1. 参数校验
        if (StrUtil.isBlank(huifuId)) {
            return Result.error("huifuId不能为空");
        }

        // 2. 查询商户记录
        MerchantOnboard merchantOnboard = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getHuifuId, huifuId)
        );
        if (merchantOnboard == null) {
            log.warn("微信实名认证失败：商户记录不存在, huifuId={}", huifuId);
            return Result.error("商户记录不存在");
        }

        // 3. 查询进件详情获取payload
        MerchantOnboardDetail detail = detailMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboardDetail>()
                .eq(MerchantOnboardDetail::getApplyNo, merchantOnboard.getApplyNo())
                .orderByDesc(MerchantOnboardDetail::getVersion)
                .last("limit 1")
        );
        if (detail == null || StrUtil.isBlank(detail.getPayloadJson())) {
            log.warn("微信实名认证失败：进件数据不存在, huifuId={}, applyNo={}", huifuId, merchantOnboard.getApplyNo());
            return Result.error("进件数据不存在");
        }

        JSONObject payload = JSONObject.parseObject(detail.getPayloadJson());
        String merchantType = merchantOnboard.getMerchantType();

        // 4. 获取法人信息
        String name = getPayloadString(payload, "legalName", "legal_name");
        if (StrUtil.isBlank(name)) {
            name = getPayloadString(payload, "regName", "reg_name");
        }

        String mobile = getPayloadString(payload, "legalMobileNo", "legal_mobile_no");
        if (StrUtil.isBlank(mobile)) {
            mobile = getPayloadString(payload, "contactMobileNo", "contact_mobile_no");
        }

        String idCardNumber = getPayloadString(payload, "legalCertNo", "legal_cert_no");

        // 5. 参数完整性校验
        if (StrUtil.isBlank(name) || StrUtil.isBlank(mobile) || StrUtil.isBlank(idCardNumber)) {
            log.warn("微信实名认证失败：法人信息不完整, huifuId={}, name={}, mobile={}, idCardNumber={}",
                    huifuId, name, mobile, idCardNumber);
            return Result.error("法人信息不完整");
        }

        // 6. 根据商户类型构建额外参数
        Map<String, Object> extraParams = new HashMap<>();

        // ========== 所有商户类型：上传身份证正反面照片 ==========
        String certFrontUrl = getPayloadString(payload, "legalCertFrontPic", "legal_cert_front_pic");
        if (StrUtil.isNotBlank(certFrontUrl)) {
            String fileId = null;
            try {
                fileId = MerUtil.setPic(certFrontUrl, "F02");
            } catch (Exception e) {
                log.warn("身份证正面第一次上传异常: url={}, error={}", certFrontUrl, e.getMessage());
            }
            if (StrUtil.isBlank(fileId)) {
                try {
                    log.info("身份证正面重试上传: url={}", certFrontUrl);
                    fileId = MerUtil.setPic(certFrontUrl, "F02");
                } catch (Exception e) {
                    log.warn("身份证正面重试上传异常: url={}, error={}", certFrontUrl, e.getMessage());
                }
            }
            if (StrUtil.isNotBlank(fileId)) {
                extraParams.put("identification_front_copy", fileId);
            } else {
                log.warn("身份证正面上传失败: url={}", certFrontUrl);
            }
        }

        String certBackUrl = getPayloadString(payload, "legalCertBackPic", "legal_cert_back_pic");
        if (StrUtil.isNotBlank(certBackUrl)) {
            String fileId = null;
            try {
                fileId = MerUtil.setPic(certBackUrl, "F03");
            } catch (Exception e) {
                log.warn("身份证反面第一次上传异常: url={}, error={}", certBackUrl, e.getMessage());
            }
            if (StrUtil.isBlank(fileId)) {
                try {
                    log.info("身份证反面重试上传: url={}", certBackUrl);
                    fileId = MerUtil.setPic(certBackUrl, "F03");
                } catch (Exception e) {
                    log.warn("身份证反面重试上传异常: url={}, error={}", certBackUrl, e.getMessage());
                }
            }
            if (StrUtil.isNotBlank(fileId)) {
                extraParams.put("identification_back_copy", fileId);
            } else {
                log.warn("身份证反面上传失败: url={}", certBackUrl);
            }
        }

        // ========== 按商户类型构建专属参数 ==========
        if ("PERSONAL".equals(merchantType)) {
            // 个人/小微商户：需要门店信息
            // 小微/个人卖家：contact_type 只能是 LEGAL
            extraParams.put("contact_type", "LEGAL");
            extraParams.put("micro_biz_type", "MICRO_TYPE_STORE");
            extraParams.put("store_name", getPayloadString(payload, "shortName", "short_name"));
            extraParams.put("store_address_code", getPayloadString(payload, "districtId", "district_id"));
            extraParams.put("store_address", getPayloadString(payload, "detailAddr", "detail_addr"));

            // 门头照（失败重试一次）
            String storeHeaderUrl = getPayloadString(payload, "storeHeaderPic", "store_header_pic");
            if (StrUtil.isNotBlank(storeHeaderUrl)) {
                String fileId = null;
                try {
                    fileId = MerUtil.setPic(storeHeaderUrl, "F22");
                } catch (Exception e) {
                    log.warn("门店门头照第一次上传异常: url={}, error={}", storeHeaderUrl, e.getMessage());
                }
                if (StrUtil.isBlank(fileId)) {
                    try {
                        log.info("门店门头照重试上传: url={}", storeHeaderUrl);
                        fileId = MerUtil.setPic(storeHeaderUrl, "F22");
                    } catch (Exception e) {
                        log.warn("门店门头照重试上传异常: url={}, error={}", storeHeaderUrl, e.getMessage());
                    }
                }
                if (StrUtil.isNotBlank(fileId)) {
                    extraParams.put("store_header_copy", fileId);
                } else {
                    log.warn("门店门头照重试后仍然上传失败: url={}", storeHeaderUrl);
                }
            }

            // 店内照（失败重试一次）
            String storeIndoorUrl = getPayloadString(payload, "storeIndoorPic", "store_indoor_pic");
            if (StrUtil.isNotBlank(storeIndoorUrl)) {
                String fileId = null;
                try {
                    fileId = MerUtil.setPic(storeIndoorUrl, "F24");
                } catch (Exception e) {
                    log.warn("店内环境照第一次上传异常: url={}, error={}", storeIndoorUrl, e.getMessage());
                }
                if (StrUtil.isBlank(fileId)) {
                    try {
                        log.info("店内环境照重试上传: url={}", storeIndoorUrl);
                        fileId = MerUtil.setPic(storeIndoorUrl, "F24");
                    } catch (Exception e) {
                        log.warn("店内环境照重试上传异常: url={}, error={}", storeIndoorUrl, e.getMessage());
                    }
                }
                if (StrUtil.isNotBlank(fileId)) {
                    extraParams.put("store_indoor_copy", fileId);
                } else {
                    log.warn("店内环境照重试后仍然上传失败: url={}", storeIndoorUrl);
                }
            }

            // 校验：门头照是汇付必填字段，必须上传成功
            if (StrUtil.isBlank((String) extraParams.get("store_header_copy"))) {
                String errorMsg = "门店门头照片上传失败，请重新上传门头照片后提交";
                merchantOnboard.setWxRejectReason(errorMsg);
                onboardMapper.updateById(merchantOnboard);
                log.warn("微信实名认证终止：门头照上传失败, huifuId={}", huifuId);
                return Result.error(errorMsg);
            }

        } else if ("ENTERPRISE".equals(merchantType)) {
            // 企业商户：需要法人受益人标识和法人地址
            extraParams.put("owner", "Y");
            extraParams.put("identification_address", getPayloadString(payload, "legalAddr", "legal_addr"));

        } else if ("INDIVIDUAL".equals(merchantType)) {
            // 个体户：无需额外参数（身份证照片已在公共区域上传）
        }

        // 上传资料耗时较长，调用汇付前再检查一次本地状态，避免并发链路已推进后重复提交新的实名申请。
        MerchantOnboard latestBeforeRequest = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getHuifuId, huifuId)
                .select(MerchantOnboard::getId, MerchantOnboard::getWxApplymentStat)
        );
        String latestApplymentStat = latestBeforeRequest == null ? null : latestBeforeRequest.getWxApplymentStat();
        if (shouldSkipDuplicateWxRealnameSubmit(latestApplymentStat)) {
            log.info("检测到微信实名流程已进入进行中阶段，跳过重复提交通道: huifuId={}, currentStat={}",
                    huifuId, latestApplymentStat);
            return Result.success("已存在进行中的实名认证流程");
        }

        // 调汇付提交前，查一次远端实名状态，防止前次提交远端已成功但本地误判为失败后重复新建申请
        // （汇付不做幂等，每次提交都会新建申请单）
        try {
            Result<Map<String, Object>> remoteQueryResult = MerUtil.wxRealNameAuthQuery(huifuId);
            if (remoteQueryResult.getCode() == 200 && remoteQueryResult.getData() != null) {
                String remoteApplymentStat = StrUtil.toString(remoteQueryResult.getData().get("applyment_stat"));
                if (shouldSkipDuplicateWxRealnameSubmit(remoteApplymentStat)) {
                    log.info("远端已存在进行中的实名认证申请，跳过重复提交: huifuId={}, remoteStat={}",
                            huifuId, remoteApplymentStat);
                    onboardMapper.update(null,
                        new LambdaUpdateWrapper<MerchantOnboard>()
                            .eq(MerchantOnboard::getId, merchantOnboard.getId())
                            .eq(MerchantOnboard::getWxApplymentStat, "TRIGGERING")
                            .set(MerchantOnboard::getWxApplymentStat, remoteApplymentStat)
                            .set(MerchantOnboard::getUpdateTime, new Date())
                    );
                    try {
                        queryAndSyncWxRealNameAuthStatus(huifuId);
                    } catch (Exception syncEx) {
                        log.warn("预检查命中后同步远端实名状态失败（已推进 applymentStat）: huifuId={}, error={}",
                                huifuId, syncEx.getMessage());
                    }
                    return Result.success("远端已存在进行中的实名认证流程");
                }
            }
        } catch (Exception e) {
            log.warn("提交前远端实名状态预检查失败，不阻塞提交流程: huifuId={}, error={}", huifuId, e.getMessage());
        }

        log.info("执行微信实名认证: huifuId={}, merchantType={}, name={}, mobile={}, extraParams={}",
                huifuId, merchantType, name, mobile, extraParams);

        // 7. 调用汇付实名认证接口
        long startTime = System.currentTimeMillis();
        Result<String> result = MerUtil.wxRealNameAuth(
                huifuId,
                name,
                mobile,
                idCardNumber,
                extraParams
        );
        logApiRequest("wxRealNameAuth", merchantOnboard.getApplyNo(), huifuId, merchantOnboard.getUserId(),
                JSON.toJSONString(extraParams), result, startTime);

        if (result.getCode() == 200) {
            log.info("微信实名认证请求成功: huifuId={}, response={}", huifuId, result.getData());
            MerchantOnboard latest = onboardMapper.selectById(merchantOnboard.getId());
            String currentStat = latest == null ? null : latest.getWxApplymentStat();
            boolean canInitToAudit = StrUtil.isBlank(currentStat)
                    || "TRIGGERING".equals(currentStat)
                    || "APPLYMENT_STATE_NOAPPLY".equals(currentStat)
                    || "APPLYMENT_STATE_EDITTING".equals(currentStat);

            LambdaUpdateWrapper<MerchantOnboard> successUpdate = new LambdaUpdateWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getId, merchantOnboard.getId())
                    .set(MerchantOnboard::getWxRejectReason, null)
                    .set(MerchantOnboard::getUpdateTime, new Date());

            if (canInitToAudit) {
                successUpdate.set(MerchantOnboard::getWxApplymentStat, "APPLYMENT_STATE_WAITTING_FOR_AUDIT");
            }

            onboardMapper.update(null, successUpdate);
            log.info("微信实名认证成功后状态处理完成: huifuId={}, currentStat={}, initToAudit={}",
                    huifuId, currentStat, canInitToAudit);

            // 成功后延迟查询一次真实状态（失败不查）
            asyncExecutor.execute(() -> {
                try {
                    Thread.sleep(3000L);
                    queryAndSyncWxRealNameAuthStatus(huifuId);
                } catch (Exception e) {
                    log.warn("延迟查询微信实名状态失败: huifuId={}, error={}", huifuId, e.getMessage());
                }
            });
        } else {
            log.warn("微信实名认证请求失败: huifuId={}, error={}", huifuId, result.getMessage());
            // 失败时保存错误原因并标记提交失败（失败不触发查询）
            onboardMapper.update(null,
                new LambdaUpdateWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getId, merchantOnboard.getId())
                    .set(MerchantOnboard::getWxApplymentStat, "APPLYMENT_STATE_NOAPPLY")
                    .set(MerchantOnboard::getWxRejectReason, translateWxRealnameError(result.getMessage()))
                    .set(MerchantOnboard::getWxRealnameQrcodeUrl, null)
                    .set(MerchantOnboard::getWxRealnameQrcodeHash, null)
                    .set(MerchantOnboard::getWxRealnameLastSyncTime, null)
                    .set(MerchantOnboard::getUpdateTime, new Date())
            );
        }

        return result;
    }

    /**
     * 微信实名认证（独立接口）
     *
     * @param huifuId 汇付客户ID
     * @return 结果
     */
    @Override
    public Result<String> wxRealNameAuth(String huifuId) {
        return doWxRealNameAuth(huifuId);
    }

    /**
     * 重新上传图片并重试微信实名认证
     */
    @Override
    public Result<String> retryWxRealNameAuth(WxRealnameRetryRequest request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error("未登录");
        }
        MerchantOnboard merchant = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getUserId, userId)
                .eq(MerchantOnboard::getMerchantType, request.getMerchantType())
        );
        if (merchant == null) {
            return Result.error("未找到进件记录");
        }
        boolean canRetry = "R".equals(merchant.getWxStatus()) || isWxRealnameFailedStatus(merchant.getWxApplymentStat());
        if (!canRetry) {
            return Result.error("当前状态不需要实名认证");
        }

        // 1. 更新 payload 中的图片字段
        MerchantOnboardDetail detail = detailMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboardDetail>()
                .eq(MerchantOnboardDetail::getApplyNo, merchant.getApplyNo())
                .orderByDesc(MerchantOnboardDetail::getVersion)
                .last("limit 1")
        );
        if (detail == null || StrUtil.isBlank(detail.getPayloadJson())) {
            return Result.error("进件数据不存在");
        }

        JSONObject payload = JSONObject.parseObject(detail.getPayloadJson());

        if (StrUtil.isNotBlank(request.getStoreHeaderPic())) {
            payload.put("storeHeaderPic", request.getStoreHeaderPic());
        }
        if (StrUtil.isNotBlank(request.getStoreIndoorPic())) {
            payload.put("storeIndoorPic", request.getStoreIndoorPic());
        }
        if (StrUtil.isNotBlank(request.getLegalCertFrontPic())) {
            payload.put("legalCertFrontPic", request.getLegalCertFrontPic());
        }
        if (StrUtil.isNotBlank(request.getLegalCertBackPic())) {
            payload.put("legalCertBackPic", request.getLegalCertBackPic());
        }

        detail.setPayloadJson(payload.toJSONString());
        detailMapper.updateById(detail);

        // 2. 清除旧的错误信息并重置状态（显式置空，避免被忽略）
        onboardMapper.update(null,
            new LambdaUpdateWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getId, merchant.getId())
                .set(MerchantOnboard::getWxRejectReason, null)
                .set(MerchantOnboard::getWxApplymentStat, null)
                .set(MerchantOnboard::getWxRealnameQrcodeUrl, null)
                .set(MerchantOnboard::getWxRealnameQrcodeHash, null)
                .set(MerchantOnboard::getWxRealnameLastSyncTime, null)
                .set(MerchantOnboard::getWxStatus, "R")
                .set(MerchantOnboard::getUpdateTime, new Date())
        );

        log.info("重试微信实名认证: userId={}, huifuId={}, merchantType={}", userId, merchant.getHuifuId(), request.getMerchantType());

        // 3. 重新调用实名认证
        return doWxRealNameAuth(merchant.getHuifuId());
    }

    // ==================== 支付宝实名认证接口 ====================

    /**
     * 执行支付宝实名认证（核心方法）
     * 回调接口和独立接口都调用此方法，保持逻辑唯一性
     *
     * @param huifuId 汇付客户ID
     * @return 结果
     */
    private Result<String> doAliRealNameAuth(String huifuId) {
        // 1. 参数校验
        if (StrUtil.isBlank(huifuId)) {
            return Result.error("huifuId不能为空");
        }

        // 2. 查询商户记录
        MerchantOnboard merchantOnboard = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getHuifuId, huifuId)
        );
        if (merchantOnboard == null) {
            log.warn("支付宝实名认证失败：商户记录不存在, huifuId={}", huifuId);
            return Result.error("商户记录不存在");
        }

        // 3. 查询进件详情获取payload
        MerchantOnboardDetail detail = detailMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboardDetail>()
                .eq(MerchantOnboardDetail::getApplyNo, merchantOnboard.getApplyNo())
                .orderByDesc(MerchantOnboardDetail::getVersion)
                .last("limit 1")
        );
        if (detail == null || StrUtil.isBlank(detail.getPayloadJson())) {
            log.warn("支付宝实名认证失败：进件数据不存在, huifuId={}, applyNo={}", huifuId, merchantOnboard.getApplyNo());
            return Result.error("进件数据不存在");
        }

        JSONObject payload = JSONObject.parseObject(detail.getPayloadJson());
        String merchantType = merchantOnboard.getMerchantType();

        // 4. 构建主体信息 auth_identity_info
        JSONObject authIdentityInfo = buildAliAuthIdentityInfo(merchantOnboard, payload);

        // 5. 构建法人信息 legal_person_info
        JSONObject legalPersonInfo = buildAliLegalPersonInfo(merchantOnboard, payload);

        // 6. 构建联系人信息 contact_person_info
        JSONObject contactPersonInfo = buildAliContactPersonInfo(merchantOnboard, payload);

        // 7. 构建受益人信息 ubo_info（企业商户必填）
        JSONObject uboInfo = null;
        if ("ENTERPRISE".equals(merchantType)) {
            uboInfo = buildAliUboInfo(merchantOnboard, payload, legalPersonInfo);
        }

        log.info("执行支付宝实名认证: huifuId={}, merchantType={}", huifuId, merchantType);

        // 8. 调用汇付支付宝实名认证接口
        long startTime = System.currentTimeMillis();
        Result<String> result = MerUtil.aliRealNameAuth(
                huifuId,
                authIdentityInfo,
                legalPersonInfo,
                contactPersonInfo,
                uboInfo
        );
        JSONObject aliReqLog = new JSONObject();
        aliReqLog.put("huifu_id", huifuId);
        aliReqLog.put("auth_identity_info", authIdentityInfo);
        aliReqLog.put("legal_person_info", legalPersonInfo);
        aliReqLog.put("contact_person_info", contactPersonInfo);
        aliReqLog.put("ubo_info", uboInfo);
        logApiRequest("aliRealNameAuth", merchantOnboard.getApplyNo(), huifuId, merchantOnboard.getUserId(),
                aliReqLog.toJSONString(), result, startTime);

        if (result.getCode() == 200) {
            log.info("支付宝实名认证请求成功: huifuId={}, response={}", huifuId, result.getData());
            // 解析响应，保存申请单状态
            try {
                JSONObject response = JSONObject.parseObject(result.getData());
                String orderStatus = response.getString("order_status");
                if (StrUtil.isNotBlank(orderStatus)) {
                    merchantOnboard.setAliApplymentStat(orderStatus);
                    onboardMapper.updateById(merchantOnboard);
                    log.info("支付宝实名认证状态已保存: huifuId={}, orderStatus={}", huifuId, orderStatus);
                }
            } catch (Exception e) {
                log.warn("解析支付宝实名认证响应失败: {}", e.getMessage());
            }
        } else {
            log.warn("支付宝实名认证请求失败: huifuId={}, error={}", huifuId, result.getMessage());
        }

        return result;
    }

    /**
     * 构建支付宝主体信息
     */
    private JSONObject buildAliAuthIdentityInfo(MerchantOnboard merchantOnboard, JSONObject payload) {
        JSONObject authIdentityInfo = new JSONObject();
        String merchantType = merchantOnboard.getMerchantType();

        // 主体类型
        if ("PERSONAL".equals(merchantType)) {
            authIdentityInfo.put("business_type", "0");  // 个人/小微
        } else if ("INDIVIDUAL".equals(merchantType)) {
            authIdentityInfo.put("business_type", "5");  // 个体工商户
        } else if ("ENTERPRISE".equals(merchantType)) {
            authIdentityInfo.put("business_type", "3");  // 私营企业
        }

        // 是否金融机构
        authIdentityInfo.put("finance_institution_flag", "N");

        // 企业和个体户需要证照信息
        if ("ENTERPRISE".equals(merchantType) || "INDIVIDUAL".equals(merchantType)) {
            authIdentityInfo.put("certificate_type", "BUSINESS_CERT");  // 营业执照

            // 构建证照信息
            JSONObject certificateInfo = new JSONObject();
            certificateInfo.put("cert_number", getPayloadString(payload, "licenseNumber", "license_number"));
            certificateInfo.put("cert_merchant_name", getPayloadString(payload, "regName", "reg_name"));
            certificateInfo.put("cert_legal_person", getPayloadString(payload, "legalName", "legal_name"));
            certificateInfo.put("cert_company_address", getPayloadString(payload, "regAddr", "reg_addr"));

            String licenseBeginDate = getPayloadString(payload, "licenseBeginDate", "license_begin_date");
            if (StrUtil.isNotBlank(licenseBeginDate)) {
                certificateInfo.put("effect_time", licenseBeginDate);
            }

            String validityType = getPayloadString(payload, "licenseValidityType", "license_validity_type");
            if ("1".equals(validityType)) {
                certificateInfo.put("expire_time", "长期");
            } else {
                String licenseEndDate = getPayloadString(payload, "licenseEndDate", "license_end_date");
                if (StrUtil.isNotBlank(licenseEndDate)) {
                    certificateInfo.put("expire_time", licenseEndDate);
                }
            }

            // 营业执照照片（需要先上传获取file_id）
            String licensePicUrl = getPayloadString(payload, "licensePic", "license_pic");
            if (StrUtil.isNotBlank(licensePicUrl)) {
                String localPath = convertUrlToLocalPath(licensePicUrl);
                localPath = compressImageIfNeeded(localPath);
                String fileId = MerUtil.setPic(localPath, "F01");  // F01: 营业执照
                if (StrUtil.isNotBlank(fileId)) {
                    certificateInfo.put("cert_copy", fileId);
                }
            }

            authIdentityInfo.put("certificate_info", certificateInfo.toJSONString());
        }

        // 个人/小微需要辅助证明材料
        if ("PERSONAL".equals(merchantType)) {
            JSONObject supportCredentials = new JSONObject();
            supportCredentials.put("micro_biz_type", "MICRO_TYPE_STORE");  // 门店场所
            supportCredentials.put("store_name", getPayloadString(payload, "shortName", "short_name"));

            // 省市区信息
            supportCredentials.put("province", merchantOnboard.getProvince());
            supportCredentials.put("province_code", getPayloadString(payload, "provinceId", "province_id"));
            supportCredentials.put("city", merchantOnboard.getCity());
            supportCredentials.put("city_code", getPayloadString(payload, "cityId", "city_id"));
            supportCredentials.put("district", merchantOnboard.getDistrict());
            supportCredentials.put("district_code", getPayloadString(payload, "districtId", "district_id"));
            supportCredentials.put("store_address", getPayloadString(payload, "detailAddr", "detail_addr"));

            // 门头照
            String storeHeaderUrl = getPayloadString(payload, "storeHeaderPic", "store_header_pic");
            if (StrUtil.isNotBlank(storeHeaderUrl)) {
                String localPath = convertUrlToLocalPath(storeHeaderUrl);
                localPath = compressImageIfNeeded(localPath);
                String fileId = MerUtil.setPic(localPath, "F22");
                if (StrUtil.isNotBlank(fileId)) {
                    supportCredentials.put("store_door_img", fileId);
                }
            }

            // 店内照
            String storeIndoorUrl = getPayloadString(payload, "storeIndoorPic", "store_indoor_pic");
            if (StrUtil.isNotBlank(storeIndoorUrl)) {
                String localPath = convertUrlToLocalPath(storeIndoorUrl);
                localPath = compressImageIfNeeded(localPath);
                String fileId = MerUtil.setPic(localPath, "F24");
                if (StrUtil.isNotBlank(fileId)) {
                    supportCredentials.put("store_inner_img", fileId);
                }
            }

            authIdentityInfo.put("support_credentials", supportCredentials.toJSONString());
        }

        log.info("构建支付宝主体信息: merchantType={}, authIdentityInfo={}", merchantType, authIdentityInfo.toJSONString());
        return authIdentityInfo;
    }

    /**
     * 构建支付宝法人信息
     */
    private JSONObject buildAliLegalPersonInfo(MerchantOnboard merchantOnboard, JSONObject payload) {
        JSONObject legalPersonInfo = new JSONObject();

        legalPersonInfo.put("legal_type", "LEGAL");  // 法人
        legalPersonInfo.put("card_type", "00");  // 身份证

        String name = getPayloadString(payload, "legalName", "legal_name");
        if (StrUtil.isBlank(name)) {
            name = getPayloadString(payload, "regName", "reg_name");
        }
        legalPersonInfo.put("person_name", name);

        legalPersonInfo.put("card_no", getPayloadString(payload, "legalCertNo", "legal_cert_no"));

        String beginDate = getPayloadString(payload, "legalCertBeginDate", "legal_cert_begin_date");
        if (StrUtil.isNotBlank(beginDate)) {
            legalPersonInfo.put("effect_time", beginDate);
        }

        String validityType = getPayloadString(payload, "legalCertValidityType", "legal_cert_validity_type");
        if ("1".equals(validityType)) {
            legalPersonInfo.put("expire_time", "长期");
        } else {
            String endDate = getPayloadString(payload, "legalCertEndDate", "legal_cert_end_date");
            if (StrUtil.isNotBlank(endDate)) {
                legalPersonInfo.put("expire_time", endDate);
            }
        }

        // 身份证人像面
        String certFrontUrl = getPayloadString(payload, "legalCertFrontPic", "legal_cert_front_pic");
        if (StrUtil.isNotBlank(certFrontUrl)) {
            String localPath = convertUrlToLocalPath(certFrontUrl);
            localPath = compressImageIfNeeded(localPath);
            String fileId = MerUtil.setPic(localPath, "F02");
            if (StrUtil.isNotBlank(fileId)) {
                legalPersonInfo.put("card_front_img", fileId);
            }
        }

        // 身份证国徽面
        String certBackUrl = getPayloadString(payload, "legalCertBackPic", "legal_cert_back_pic");
        if (StrUtil.isNotBlank(certBackUrl)) {
            String localPath = convertUrlToLocalPath(certBackUrl);
            localPath = compressImageIfNeeded(localPath);
            String fileId = MerUtil.setPic(localPath, "F03");
            if (StrUtil.isNotBlank(fileId)) {
                legalPersonInfo.put("card_back_img", fileId);
            }
        }

        // 企业商户：法人是否为受益人
        if ("ENTERPRISE".equals(merchantOnboard.getMerchantType())) {
            legalPersonInfo.put("is_benefit_person", "Y");  // 默认法人是受益人
        }

        log.info("构建支付宝法人信息: legalPersonInfo={}", legalPersonInfo.toJSONString());
        return legalPersonInfo;
    }

    /**
     * 构建支付宝联系人信息
     */
    private JSONObject buildAliContactPersonInfo(MerchantOnboard merchantOnboard, JSONObject payload) {
        JSONObject contactPersonInfo = new JSONObject();

        String name = getPayloadString(payload, "legalName", "legal_name");
        if (StrUtil.isBlank(name)) {
            name = getPayloadString(payload, "regName", "reg_name");
        }
        contactPersonInfo.put("name", name);

        String mobile = getPayloadString(payload, "legalMobileNo", "legal_mobile_no");
        if (StrUtil.isBlank(mobile)) {
            mobile = getPayloadString(payload, "contactMobileNo", "contact_mobile_no");
        }
        contactPersonInfo.put("mobile", mobile);

        contactPersonInfo.put("id_card_number", getPayloadString(payload, "legalCertNo", "legal_cert_no"));

        log.info("构建支付宝联系人信息: contactPersonInfo={}", contactPersonInfo.toJSONString());
        return contactPersonInfo;
    }

    /**
     * 构建支付宝受益人信息（企业商户必填）
     */
    private JSONObject buildAliUboInfo(MerchantOnboard merchantOnboard, JSONObject payload, JSONObject legalPersonInfo) {
        // 默认使用法人作为受益人
        JSONObject uboInfo = new JSONObject();

        uboInfo.put("ubo_id_doc_name", legalPersonInfo.getString("person_name"));
        uboInfo.put("ubo_id_doc_type", "00");  // 身份证
        uboInfo.put("ubo_id_doc_number", legalPersonInfo.getString("card_no"));
        uboInfo.put("ubo_period_begin", legalPersonInfo.getString("effect_time"));
        uboInfo.put("ubo_period_end", legalPersonInfo.getString("expire_time"));
        uboInfo.put("ubo_id_doc_copy", legalPersonInfo.getString("card_front_img"));
        uboInfo.put("ubo_id_doc_copy_back", legalPersonInfo.getString("card_back_img"));

        log.info("构建支付宝受益人信息: uboInfo={}", uboInfo.toJSONString());
        return uboInfo;
    }

    /**
     * 支付宝实名认证（独立接口）
     *
     * @param huifuId 汇付客户ID
     * @return 结果
     */
    @Override
    public Result<String> aliRealNameAuth(String huifuId) {
        return doAliRealNameAuth(huifuId);
    }

    /**
     * 查询支付宝实名认证状态并同步到数据库
     */
    @Override
    public Result<Map<String, Object>> queryAndSyncAliRealNameAuthStatus(String huifuId) {
        log.info("====== 开始查询并同步支付宝实名状态: huifuId={} ======", huifuId);

        // 1. 参数校验
        if (StrUtil.isBlank(huifuId)) {
            return Result.error("huifuId不能为空");
        }

        // 2. 调用汇付API查询支付宝实名认证状态
        Result<Map<String, Object>> queryResult = MerUtil.aliRealNameAuthQuery(huifuId);
        if (queryResult.getCode() != 200) {
            log.warn("查询支付宝实名状态失败: huifuId={}, error={}", huifuId, queryResult.getMessage());
            return Result.error("查询失败，请稍后再试：" + queryResult.getMessage());
        }

        Map<String, Object> data = queryResult.getData();
        if (data == null) {
            log.warn("查询支付宝实名状态返回空数据: huifuId={}", huifuId);
            return Result.error("查询失败，返回数据为空，请稍后再试");
        }

        // 3. 查询本地商户记录
        MerchantOnboard merchant = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getHuifuId, huifuId)
        );
        if (merchant == null) {
            log.info("本地商户记录不存在，跳过同步，仅返回汇付数据: huifuId={}", huifuId);
            return queryResult;
        }

        // 4. 解析实名认证状态
        String orderStatus = StrUtil.toString(data.get("order_status"));
        String authorizeStat = StrUtil.toString(data.get("authorize_stat"));
        String qrcodeUrl = StrUtil.toString(data.get("qrcode"));
        String smid = StrUtil.toString(data.get("smid"));
        String currentAliStatus = merchant.getAliStatus();

        log.info("支付宝实名状态: order_status={}, authorize_stat={}, 当前ali_status={}",
            orderStatus, authorizeStat, currentAliStatus);

        // 5. 根据实名状态更新 ali_status
        String newAliStatus = null;
        String statusReason = null;

        if ("AUDIT_PASS".equals(orderStatus)) {
            // 审核通过
            if ("AUTHORIZED".equals(authorizeStat)) {
                // 已授权 -> 完全开通
                newAliStatus = "Y";
                statusReason = "实名认证通过且已授权";
            } else {
                // 待授权 -> 待实名认证
                newAliStatus = "R";
                statusReason = "实名认证通过，待授权";
            }
        } else if ("AUDIT_REJECT".equals(orderStatus)) {
            // 审核驳回 -> 失败
            newAliStatus = "N";
            statusReason = "实名认证被驳回";
            // 记录驳回原因
            String rejectReason = data.get("reject_reason") != null ? data.get("reject_reason").toString() : null;
            if (StrUtil.isNotBlank(rejectReason)) {
                log.warn("支付宝实名认证被驳回: huifuId={}, reason={}", huifuId, rejectReason);
                merchant.setAliRejectReason(rejectReason);
            }
        } else if ("NOT_APPLY".equals(orderStatus)) {
            // 未申请 -> 不更新
            log.info("支付宝实名认证未申请: huifuId={}", huifuId);
        } else {
            // 其他状态（审核中、待确认等） -> 保持 R
            newAliStatus = "R";
            statusReason = "实名认证处理中: " + orderStatus;
        }

        // 6. 状态更新逻辑：只"升级"不"降级"
        boolean updated = false;
        if (newAliStatus != null && !newAliStatus.equals(currentAliStatus)) {
            // 如果当前已是Y（完全开通），不降级
            if ("Y".equals(currentAliStatus)) {
                log.info("当前支付宝状态已是Y（完全开通），不降级: huifuId={}", huifuId);
            } else {
                log.info("更新支付宝状态: {} -> {} ({})", currentAliStatus, newAliStatus, statusReason);
                merchant.setAliStatus(newAliStatus);
                updated = true;
            }
        }

        // 7. 保存 order_status 到数据库（无论 ali_status 是否变化）
        if (StrUtil.isNotBlank(orderStatus) && !orderStatus.equals(merchant.getAliApplymentStat())) {
            log.info("更新支付宝实名状态码: {} -> {}", merchant.getAliApplymentStat(), orderStatus);
            merchant.setAliApplymentStat(orderStatus);
            updated = true;
        }

        // 8. 保存授权状态
        if (StrUtil.isNotBlank(authorizeStat) && !authorizeStat.equals(merchant.getAliAuthorizeStat())) {
            merchant.setAliAuthorizeStat(authorizeStat);
            updated = true;
        }

        // 9. 保存SMID
        if (StrUtil.isNotBlank(smid) && !smid.equals(merchant.getAliSmid())) {
            merchant.setAliSmid(smid);
            updated = true;
        }

        // 10. 保存二维码URL
        if (StrUtil.isNotBlank(qrcodeUrl) && !qrcodeUrl.equals(merchant.getAliRealnameQrcodeUrl())) {
            merchant.setAliRealnameQrcodeUrl(qrcodeUrl);
            updated = true;
        }

        // 11. 更新数据库
        if (updated) {
            merchant.setLastQueryTime(new Date());
            onboardMapper.updateById(merchant);
            log.info("支付宝实名状态已同步: huifuId={}, aliStatus={}, orderStatus={}",
                    huifuId, merchant.getAliStatus(), orderStatus);
        }

        return queryResult;
    }

    /**
     * 填充支付宝实名认证状态信息（从本地数据库读取）
     */
    private void enrichAliRealnameStatus(MerchantStatusForUserDTO.ChannelStatusInfo aliChannel,
                                         String applymentStat, String qrcodeUrl, String authorizeStat) {
        if (StrUtil.isBlank(applymentStat)) {
            return;
        }

        try {
            // 设置实名认证状态码
            aliChannel.setRealnameStatus(applymentStat);

            // 根据状态设置文案和提示
            switch (applymentStat) {
                case "AUDITING":
                    aliChannel.setRealnameStatusText("审核中");
                    aliChannel.setRealnameActionTip("支付宝正在审核，请耐心等待");
                    aliChannel.setNeedScanQrcode(false);
                    break;
                case "CONTACT_CONFIRM":
                    aliChannel.setRealnameStatusText("待联系人确认");
                    aliChannel.setRealnameActionTip("请使用支付宝扫描下方二维码确认联系信息");
                    aliChannel.setNeedScanQrcode(true);
                    break;
                case "LEGAL_CONFIRM":
                    aliChannel.setRealnameStatusText("待法人确认");
                    aliChannel.setRealnameActionTip("请使用支付宝扫描下方二维码完成法人确认");
                    aliChannel.setNeedScanQrcode(true);
                    break;
                case "AUDIT_PASS":
                    // 审核通过后检查授权状态
                    if ("AUTHORIZED".equals(authorizeStat)) {
                        aliChannel.setRealnameStatusText("已认证");
                        aliChannel.setRealnameActionTip("支付宝实名认证已完成");
                        aliChannel.setNeedScanQrcode(false);
                    } else {
                        aliChannel.setRealnameStatusText("待经办人授权");
                        aliChannel.setRealnameActionTip("请使用支付宝扫描下方二维码完成授权");
                        aliChannel.setNeedScanQrcode(true);
                    }
                    break;
                case "AUDIT_REJECT":
                    aliChannel.setRealnameStatusText("审核驳回");
                    aliChannel.setRealnameActionTip("申请被驳回，请检查信息后重新提交");
                    aliChannel.setNeedScanQrcode(false);
                    break;
                case "AUDIT_FREEZE":
                    aliChannel.setRealnameStatusText("已冻结");
                    aliChannel.setRealnameActionTip("该主体已完成过入驻，请使用支付宝扫描下方二维码完成授权");
                    aliChannel.setNeedScanQrcode(true);
                    break;
                case "CANCELED":
                    aliChannel.setRealnameStatusText("已撤回");
                    aliChannel.setRealnameActionTip("申请已撤回，请重新提交实名认证");
                    aliChannel.setNeedScanQrcode(false);
                    break;
                case "NOT_APPLY":
                    aliChannel.setRealnameStatusText("未申请");
                    aliChannel.setRealnameActionTip("请先完成支付宝实名认证申请");
                    aliChannel.setNeedScanQrcode(false);
                    break;
                default:
                    aliChannel.setRealnameStatusText("处理中");
                    aliChannel.setRealnameActionTip("实名认证处理中，请稍后查询");
                    aliChannel.setNeedScanQrcode(false);
            }

            // 如果需要扫码，设置二维码URL
            if (Boolean.TRUE.equals(aliChannel.getNeedScanQrcode()) && StrUtil.isNotBlank(qrcodeUrl)) {
                aliChannel.setRealnameQrcodeUrl(qrcodeUrl);
            }

            log.info("支付宝实名认证状态: status={}, statusText={}",
                    applymentStat, aliChannel.getRealnameStatusText());

        } catch (Exception e) {
            log.error("填充支付宝实名认证状态异常: error={}", e.getMessage(), e);
        }
    }

    /**
     * 微信商户配置
     * 配置微信公众号和小程序支付的APPID和授权目录
     * 自动从数据库获取商户信息和渠道配置
     */
    @Override
    public Result<String> wxMerchantConfig(Long userId, String huifuId, String feeType, String wxAppletAppId) {
        MerchantOnboard merchantOnboard = findMerchantForWxConfig(userId, huifuId);
        if (merchantOnboard == null) {
            return Result.error("未找到商户记录");
        }
        return tryTriggerWxMerchantConfig(merchantOnboard, "manual", feeType, wxAppletAppId, true);
    }

    private MerchantOnboard findMerchantForWxConfig(Long userId, String huifuId) {
        if (StrUtil.isNotBlank(huifuId)) {
            return onboardMapper.selectOne(
                new LambdaQueryWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getHuifuId, huifuId)
            );
        }
        return onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getUserId, userId)
                .orderByDesc(MerchantOnboard::getCreateTime)
                .last("limit 1")
        );
    }

    private Result<String> executeWxMerchantConfigRequest(MerchantOnboard merchantOnboard, String feeType, String wxAppletAppId) {
        if (StrUtil.isBlank(merchantOnboard.getHuifuId())) {
            return Result.error("商户未完成进件，缺少汇付客户ID");
        }

        // 2. 从渠道配置表获取小程序APPID
        String appletAppId = wxAppletAppId;
        PaymentChannelConfig channelConfig = channelConfigMapper.selectByChannelCode("DOUGONG");
        if (StrUtil.isBlank(appletAppId)) {
            if (channelConfig != null && StrUtil.isNotBlank(channelConfig.getAppId())) {
                appletAppId = channelConfig.getAppId();
            }
        }
        if (StrUtil.isBlank(appletAppId)) {
            return Result.error("未找到小程序APPID配置");
        }
        String wxWoaAppId = null;
        if (channelConfig != null && StrUtil.isNotBlank(channelConfig.getServiceAppId())) {
            wxWoaAppId = channelConfig.getServiceAppId();
        }
        if (StrUtil.isBlank(wxWoaAppId)) {
            return Result.error("未找到公众号APPID配置");
        }

        // 3. 构建请求参数
        WxMerchantConfigRequest request = new WxMerchantConfigRequest();
        request.setHuifuId(merchantOnboard.getHuifuId());
        request.setFeeType(StrUtil.isNotBlank(feeType) ? feeType : "02");
        request.setWxAppletAppId(appletAppId);
        request.setWxWoaAppId(wxWoaAppId);

        // 4. 设置回调地址
        request.setAsyncReturnUrl(systemConfigService.getApiBaseUrl() + "/callback/merchant/onboard/notify/wxConfig");

        log.info("微信商户配置请求: huifuId={}, feeType={}, wxAppletAppId={}, asyncReturnUrl={}",
                request.getHuifuId(), request.getFeeType(), request.getWxAppletAppId(), request.getAsyncReturnUrl());

        // 5. 调用汇付接口
        long startTime = System.currentTimeMillis();
        Result<String> result = MerUtil.wxMerchantConfig(request);
        logApiRequest("wxMerchantConfig", merchantOnboard.getApplyNo(), merchantOnboard.getHuifuId(), merchantOnboard.getUserId(),
                JSON.toJSONString(request), result, startTime);
        return result;
    }

    /**
     * 获取用户端商户状态
     */
    @Override
    public MerchantStatusForUserDTO getUserStatus(String type) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED.code(), "未登录");
        }

        // 查询商户记录
        LambdaQueryWrapper<MerchantOnboard> wrapper = new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getUserId, userId);
        if (StrUtil.isNotBlank(type)) {
            wrapper.eq(MerchantOnboard::getMerchantType, type);
        }
        wrapper.orderByDesc(MerchantOnboard::getId).last("limit 1");

        MerchantOnboard mo = onboardMapper.selectOne(wrapper);
        if (mo == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND.code(), "未找到进件记录");
        }

        // 判断是否需要实时查询微信实名状态（只有协议已签且待扫码状态才查API）
        if ("R".equals(mo.getWxStatus()) && StrUtil.isNotBlank(mo.getHuifuId())
                && "Y".equals(mo.getAgreementStatus())
                && needQueryWxRealnameStatus(mo.getWxApplymentStat())
                && shouldQueryWxRealnameNow(mo)) {
            log.info("微信待实名且需要扫码，实时查询状态: huifuId={}, applymentStat={}",
                    mo.getHuifuId(), mo.getWxApplymentStat());
            // 调用汇付API同步最新状态到数据库
            queryAndSyncWxRealNameAuthStatus(mo.getHuifuId());
            // 重新查询更新后的数据
            mo = onboardMapper.selectById(mo.getId());
        }

        return buildUserStatusDTO(mo);
    }

    /**
     * 判断是否需要查询微信实名状态（需要用户扫码的状态才查）
     */
    private boolean needQueryWxRealnameStatus(String applymentStat) {
        // 没有状态，需要查询
        if (StrUtil.isBlank(applymentStat)) {
            return true;
        }
        // 需要扫码的状态才查询API
        return "APPLYMENT_STATE_WAITTING_FOR_CONFIRM_CONTACT".equals(applymentStat)
                || "APPLYMENT_STATE_WAITTING_FOR_CONFIRM_LEGALPERSON".equals(applymentStat)
                || "APPLYMENT_STATE_PASSED".equals(applymentStat)  // PASSED 但 wx_status 还是 R，说明未授权
                || "APPLYMENT_STATE_FREEZED".equals(applymentStat);
    }

    private boolean shouldQueryWxRealnameNow(MerchantOnboard mo) {
        Date lastSyncTime = mo.getWxRealnameLastSyncTime();
        if (lastSyncTime == null) {
            return true;
        }
        return DateUtil.between(lastSyncTime, new Date(), DateUnit.SECOND) >= WX_REALNAME_QUERY_INTERVAL_SECONDS;
    }

    /**
     * 计算整体状态
     */
    private void calculateOverallStatus(MerchantStatusForUserDTO dto, MerchantOnboard mo, String wxApplymentStat) {
        String status = mo.getStatus();
        String busiStatus = mo.getBusiOpenStatus();

        // 1. 进件阶段
        // 1.0 提交汇付失败（SUBMITTED 状态但有 rejectReason，说明异步调用汇付失败）
        if ("SUBMITTED".equals(status) && StrUtil.isNotBlank(mo.getRejectReason())) {
            dto.setOverallStatus("SUBMIT_FAILED");
            dto.setOverallStatusText("提交失败");
            dto.setOverallStatusColor("red");
            dto.setActionTip("提交失败，请查看详细信息并重新提交");
            dto.setCanOperate(true); // 可以重新提交
            return;
        }

        // 1.1 正常提交中 / 审核中
        if ("SUBMITTED".equals(status) || "PENDING".equals(status)) {
            dto.setOverallStatus("ONBOARD_AUDITING");
            dto.setOverallStatusText("资料提交中");
            dto.setOverallStatusColor("blue");
            dto.setActionTip("您的资料正在提交至审核系统，请稍候...");
            dto.setCanOperate(false);
            return;
        }

        if ("REJECTED".equals(status)) {
            dto.setOverallStatus("ONBOARD_REJECTED");
            dto.setOverallStatusText("进件被拒绝");
            dto.setOverallStatusColor("red");
            dto.setActionTip("进件被拒绝，请查看详细信息修改后重新提交");
            dto.setCanOperate(true); // 可以补件
            return;
        }

        if ("SUPPLEMENTING".equals(status)) {
            dto.setOverallStatus("SUPPLEMENTING");
            dto.setOverallStatusText("补件审核中");
            dto.setOverallStatusColor("orange");
            dto.setActionTip("您的补件材料正在审核中");
            dto.setCanOperate(false);
            return;
        }

        if ("FROZEN".equals(status)) {
            dto.setOverallStatus("FROZEN");
            dto.setOverallStatusText("账户已冻结");
            dto.setOverallStatusColor("red");
            dto.setActionTip("您的账户已被冻结，请联系客服");
            dto.setCanOperate(false);
            return;
        }

        // 2. 进件已通过，检查业务开通
        if (!"APPROVED".equals(status)) {
            dto.setOverallStatus("UNKNOWN");
            dto.setOverallStatusText("未知状态");
            dto.setOverallStatusColor("gray");
            dto.setCanOperate(false);
            return;
        }

        // 业务开通状态
        if (busiStatus == null || "PENDING".equals(busiStatus)) {
            dto.setOverallStatus("BUSI_PENDING");
            dto.setOverallStatusText("待开通业务");
            dto.setOverallStatusColor("orange");
            dto.setActionTip("进件已通过，请开通支付业务");
            dto.setCanOperate(true); // 可以开通业务
            return;
        }

        if ("FAILED".equals(busiStatus)) {
            dto.setOverallStatus("BUSI_FAILED");
            dto.setOverallStatusText("业务开通失败");
            dto.setOverallStatusColor("red");
            dto.setActionTip("业务开通失败，请查看详细信息或联系客服");
            dto.setCanOperate(true); // 可以重试
            return;
        }

        // 3. 业务开通中，检查协议
        if (!"Y".equals(mo.getAgreementStatus())) {
            dto.setOverallStatus("AGREEMENT_PENDING");
            dto.setOverallStatusText("待签署协议");
            dto.setOverallStatusColor("orange");
            dto.setActionTip("请查看短信或邮件，完成电子协议签署");
            dto.setCanOperate(false);
            return;
        }

        // 3.5 微信商户绑定失败（wx_status=N 且 busiOpenError 有内容）或绑定卡死（R + INIT/空 且早已触发过）
        boolean wxConfigFailed = "N".equals(mo.getWxStatus()) && StrUtil.isNotBlank(mo.getBusiOpenError());
        // 卡死判定排除实名认证明确被拒的状态，避免覆盖下面 3.55/3.6 的实名失败展示
        boolean wxConfigStalled = !isWxRealnameFailedStatus(wxApplymentStat) && isWxConfigStalledForRetry(mo);
        if (wxConfigFailed || wxConfigStalled) {
            dto.setOverallStatus("WX_CONFIG_FAILED");
            dto.setOverallStatusText(wxConfigFailed ? "微信商户绑定失败" : "微信商户绑定未完成");
            dto.setOverallStatusColor("red");
            dto.setActionTip(StrUtil.isNotBlank(mo.getBusiOpenError())
                    ? mo.getBusiOpenError()
                    : "微信商户绑定长时间未完成，可点击重新绑定重试");
            // 人工重试门槛：不再要求 retryCount < 上限（否则兜底任务跑满计数后前端连按钮都不给，
            // 人工出口被彻底堵死）；重绑时后端会清零计数并重新开始。
            boolean canRetry = isWxConfigRetryable(mo);
            dto.setCanOperate(canRetry);
            dto.setCanRetryWxConfig(canRetry);
            return;
        }

        // 3.55 实名认证提交失败（NOAPPLY + 有拒绝原因）
        if ("APPLYMENT_STATE_NOAPPLY".equals(wxApplymentStat)
                && StrUtil.isNotBlank(mo.getWxRejectReason())
                && "R".equals(mo.getWxStatus())) {
            dto.setOverallStatus("REALNAME_FAILED");
            dto.setOverallStatusText("实名认证提交失败");
            dto.setOverallStatusColor("red");
            dto.setActionTip(mo.getWxRejectReason());
            dto.setCanOperate(true);
            return;
        }

        // 3.6 实名认证失败（微信）
        if (isWxRealnameFailedStatus(wxApplymentStat) && !"Y".equals(mo.getWxStatus())) {
            dto.setOverallStatus("REALNAME_FAILED");
            dto.setOverallStatusText("实名认证失败");
            dto.setOverallStatusColor("red");
            dto.setActionTip(StrUtil.isNotBlank(mo.getWxRejectReason()) ? mo.getWxRejectReason() : "实名认证失败，请重新提交");
            dto.setCanOperate(true);
            return;
        }

        // 4. 检查渠道开通状态
        boolean hasProcessing = "P".equals(mo.getWxStatus()) || "P".equals(mo.getAliStatus())
                || "P".equals(mo.getUnionStatus()) || "P".equals(mo.getBankStatus());
        boolean hasRealnamePending = "R".equals(mo.getWxStatus()) || "R".equals(mo.getAliStatus());
        boolean hasSuccess = "Y".equals(mo.getWxStatus()) || "Y".equals(mo.getAliStatus())
                || "Y".equals(mo.getUnionStatus()) || "Y".equals(mo.getBankStatus());
        boolean allFailed = isAllChannelFailed(mo);

        if (hasProcessing) {
            dto.setOverallStatus("CHANNEL_PROCESSING");
            dto.setOverallStatusText("渠道开通中");
            dto.setOverallStatusColor("blue");
            dto.setActionTip("支付渠道正在开通中，预计1-3个工作日");
            dto.setCanOperate(false);
            return;
        }

        if (hasRealnamePending) {
            dto.setOverallStatus("REALNAME_PENDING");
            dto.setOverallStatusColor("orange");
            dto.setCanOperate(false);
            // 根据微信实名认证的实际状态动态设置文案
            setRealnameOverallTip(dto, wxApplymentStat, mo.getWxRejectReason(), mo.getWxAuthorizeStat());
            return;
        }

        if (hasSuccess) {
            dto.setOverallStatus("SUCCESS");
            dto.setOverallStatusText("开通成功");
            dto.setOverallStatusColor("green");
            dto.setActionTip("您已成功开通支付业务，可正常收款");
            dto.setCanOperate(false);
            return;
        }

        if (allFailed) {
            dto.setOverallStatus("CHANNEL_FAILED");
            dto.setOverallStatusText("渠道开通失败");
            dto.setOverallStatusColor("red");
            dto.setActionTip("所有支付渠道开通失败，请联系客服");
            dto.setCanOperate(true);
            return;
        }

        // 默认：处理中
        dto.setOverallStatus("PROCESSING");
        dto.setOverallStatusText("处理中");
        dto.setOverallStatusColor("blue");
        dto.setActionTip("业务正在处理中，请耐心等待");
        dto.setCanOperate(false);
    }

    /**
     * 判断是否所有申请的渠道都失败了
     * R 状态不算失败（渠道已通过，待实名认证）
     * wx_status=N 但 busiOpenStatus=SUCCESS 时说明是小程序配置失败，不算渠道失败
     */
    private boolean isAllChannelFailed(MerchantOnboard mo) {
        boolean hasApplied = false;
        boolean allFailed = true;

        if (mo.getWxStatus() != null) {
            hasApplied = true;
            // wx=N 且业务整体已开通成功，说明是小程序配置失败而非渠道审核失败，不计入allFailed
            boolean wxConfigFailOnly = "N".equals(mo.getWxStatus())
                    && "SUCCESS".equals(mo.getBusiOpenStatus())
                    && StrUtil.isNotBlank(mo.getBusiOpenError());
            if (!"N".equals(mo.getWxStatus()) || wxConfigFailOnly) allFailed = false;
        }
        if (mo.getAliStatus() != null) {
            hasApplied = true;
            if (!"N".equals(mo.getAliStatus())) allFailed = false;
        }
        if (mo.getUnionStatus() != null) {
            hasApplied = true;
            if (!"N".equals(mo.getUnionStatus())) allFailed = false;
        }
        if (mo.getBankStatus() != null) {
            hasApplied = true;
            if (!"N".equals(mo.getBankStatus())) allFailed = false;
        }

        return hasApplied && allFailed;
    }

    /**
     * 构建步骤进度
     */
    private List<MerchantStatusForUserDTO.StepInfo> buildSteps(MerchantOnboard mo) {
        List<MerchantStatusForUserDTO.StepInfo> steps = new java.util.ArrayList<>();

        String status = mo.getStatus();
        boolean approved = "APPROVED".equals(status) || "FROZEN".equals(status);
        boolean hasProcessing = "P".equals(mo.getWxStatus()) || "P".equals(mo.getAliStatus())
                || "P".equals(mo.getUnionStatus()) || "P".equals(mo.getBankStatus());
        boolean hasRealnamePending = "R".equals(mo.getWxStatus()) || "R".equals(mo.getAliStatus());
        boolean hasSuccess = "Y".equals(mo.getWxStatus()) || "Y".equals(mo.getAliStatus())
                || "Y".equals(mo.getUnionStatus()) || "Y".equals(mo.getBankStatus());
        boolean allFailed = isAllChannelFailed(mo);
        boolean agreementSigned = "Y".equals(mo.getAgreementStatus());
        boolean realnameFailed = isWxRealnameFailedStatus(mo.getWxApplymentStat()) && !"N".equals(mo.getWxStatus());
        // 小程序配置失败：wx_status=N 且 busiOpenStatus=SUCCESS 且有 busiOpenError
        boolean wxConfigFailed = "N".equals(mo.getWxStatus())
                && "SUCCESS".equals(mo.getBusiOpenStatus())
                && StrUtil.isNotBlank(mo.getBusiOpenError());

        // 步骤1：进件提交
        steps.add(new MerchantStatusForUserDTO.StepInfo(1, "进件提交", "completed"));

        // 步骤2：进件审核
        String step2Status;
        if ("SUBMITTED".equals(status) || "PENDING".equals(status) || "SUPPLEMENTING".equals(status)) {
            step2Status = "processing";
        } else if ("REJECTED".equals(status)) {
            step2Status = "failed";
        } else if (approved) {
            step2Status = "completed";
        } else {
            step2Status = "pending";
        }
        steps.add(new MerchantStatusForUserDTO.StepInfo(2, "进件审核", step2Status));

        // 步骤3：渠道审核
        String step3Status;
        if (!approved) {
            step3Status = "pending";
        } else if (hasSuccess || hasRealnamePending || wxConfigFailed) {
            // wxConfigFailed 说明渠道审核通过了，只是后续配置失败
            step3Status = "completed";
        } else if (hasProcessing) {
            step3Status = "processing";
        } else if (allFailed) {
            step3Status = "failed";
        } else {
            step3Status = "pending";
        }
        steps.add(new MerchantStatusForUserDTO.StepInfo(3, "渠道审核", step3Status));

        // 步骤4：协议签署（新增）
        String step4Status;
        if (!approved || hasProcessing || allFailed) {
            step4Status = "pending";
        } else if (agreementSigned) {
            step4Status = "completed";
        } else if (hasRealnamePending || hasSuccess || realnameFailed || wxConfigFailed) {
            // 渠道已通过但协议未签 → 协议签署是当前活跃步骤
            step4Status = "processing";
        } else {
            step4Status = "pending";
        }
        steps.add(new MerchantStatusForUserDTO.StepInfo(4, "协议签署", step4Status));

        // 步骤5：实名认证（原步骤4，增加协议前置条件）
        String step5Status;
        if (!approved || hasProcessing || allFailed || !agreementSigned) {
            // 协议未签 → 实名认证还未到
            step5Status = "pending";
        } else if (realnameFailed) {
            step5Status = "failed";
        } else if (hasRealnamePending) {
            step5Status = "processing";
        } else if (hasSuccess || wxConfigFailed) {
            // wxConfigFailed 时实名认证本身已通过
            step5Status = "completed";
        } else {
            step5Status = "pending";
        }
        steps.add(new MerchantStatusForUserDTO.StepInfo(5, "实名认证", step5Status));

        // 步骤6：渠道开通（原步骤5）
        String step6Status;
        if (!approved || hasProcessing || hasRealnamePending || !agreementSigned || realnameFailed) {
            step6Status = "pending";
        } else if (wxConfigFailed) {
            // 小程序配置失败，渠道开通步骤标为失败
            step6Status = "failed";
        } else if (hasSuccess) {
            step6Status = "completed";
        } else if (allFailed) {
            step6Status = "failed";
        } else {
            step6Status = "pending";
        }
        steps.add(new MerchantStatusForUserDTO.StepInfo(6, "渠道开通", step6Status));

        return steps;
    }

    /**
     * 业务开通状态文案转换
     */
    private String convertBusiOpenStatusText(String status) {
        if (status == null) return "待开通";
        switch (status) {
            case "PENDING": return "待开通";
            case "PROCESSING": return "处理中";
            case "AUDITING": return "审核中";
            case "SUCCESS": return "开通成功";
            case "FAILED": return "开通失败";
            default: return "未知";
        }
    }

    /**
     * 协议签署状态文案转换
     */
    private String convertAgreementStatusText(String status) {
        if (status == null) return "待签署";
        switch (status) {
            case "Y": return "已签署";
            case "N": return "未签署";
            case "P": return "待签署";
            default: return "未知";
        }
    }

    /**
     * 获取用户所有类型的商户状态
     */
    @Override
    public Map<String, MerchantStatusForUserDTO> getUserStatusAll() {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED.code(), "未登录");
        }

        // 一次查询该用户所有进件记录
        List<MerchantOnboard> allRecords = onboardMapper.selectList(
                new LambdaQueryWrapper<MerchantOnboard>()
                        .eq(MerchantOnboard::getUserId, userId)
                        .orderByDesc(MerchantOnboard::getId)
        );

        // 按类型分组，每种类型取最新一条
        Map<String, MerchantOnboard> latestByType = new java.util.HashMap<>();
        for (MerchantOnboard record : allRecords) {
            String type = record.getMerchantType();
            if (type != null && !latestByType.containsKey(type)) {
                latestByType.put(type, record);
            }
        }

        // 构建返回结果
        Map<String, MerchantStatusForUserDTO> result = new java.util.LinkedHashMap<>();

        // 按固定顺序返回三种类型
        String[] types = {"PERSONAL", "INDIVIDUAL", "ENTERPRISE"};
        for (String type : types) {
            MerchantOnboard mo = latestByType.get(type);
            if (mo != null) {
                try {
                    result.put(type, buildUserStatusDTO(mo));
                } catch (Exception e) {
                    log.error("构建商户状态DTO异常: type={}, applyNo={}, error={}", type, mo.getApplyNo(), e.getMessage(), e);
                    result.put(type, null);
                }
            } else {
                result.put(type, null);
            }
        }

        return result;
    }

    /**
     * 构建用户状态DTO
     */
    private MerchantStatusForUserDTO buildUserStatusDTO(MerchantOnboard mo) {
        MerchantStatusForUserDTO dto = new MerchantStatusForUserDTO();
        dto.setApplyNo(mo.getApplyNo());
        dto.setMerchantType(mo.getMerchantType());
        dto.setMerchantName(mo.getMerchantName());
        dto.setHuifuId(mo.getHuifuId());
        dto.setMerStat(mo.getMerStat());
        dto.setUpdateTime(fmt(mo.getUpdateTime()));

        // 进件状态
        dto.setOnboardStatus(mo.getStatus());
        dto.setOnboardStatusText(stateMachineService.getStatusDescription(mo.getStatus()));
        dto.setRejectReason(mo.getRejectReason());

        // 业务开通状态
        dto.setBusiOpenStatus(mo.getBusiOpenStatus());
        dto.setBusiOpenStatusText(convertBusiOpenStatusText(mo.getBusiOpenStatus()));
        dto.setBusiOpenError(mo.getBusiOpenError());

        // 协议签署状态
        dto.setAgreementStatus(mo.getAgreementStatus());
        dto.setAgreementStatusText(convertAgreementStatusText(mo.getAgreementStatus()));
        boolean agreementSigned = isAgreementSignedStatus(mo.getAgreementStatus());

        // 各渠道状态
        // 如果微信状态为R（待实名认证），从本地数据填充实名认证状态（不再实时调汇付接口）
        String wxApplymentStat = mo.getWxApplymentStat();
        MerchantStatusForUserDTO.ChannelStatusInfo wxChannel = null;
        if (agreementSigned) {
            wxChannel = new MerchantStatusForUserDTO.ChannelStatusInfo(
                    "WX", "微信支付", mo.getWxStatus(), mo.getWxSubMerId());
            String wxRealnameQrcodeUrl = mo.getWxRealnameQrcodeUrl();
            String wxRealnameQrcodeHash = mo.getWxRealnameQrcodeHash();
            String wxAuthorizeStat = mo.getWxAuthorizeStat();
            String wxRejectReason = mo.getWxRejectReason();
            // 防御性处理：过滤字符串 "null"（历史数据问题）
            if ("null".equals(wxRejectReason)) {
                wxRejectReason = null;
            }
            if (StrUtil.isNotBlank(wxApplymentStat)) {
                enrichWxRealnameStatus(wxChannel, wxApplymentStat, wxRealnameQrcodeUrl, wxRealnameQrcodeHash,
                        wxRejectReason, wxAuthorizeStat);
            }

            if (wxChannel != null && !"Y".equals(mo.getWxStatus())) {
                String wxDisplayStage = wxChannel.getRealnameDisplayStage();
                if ("PASSED_WAIT_CONFIG".equals(wxDisplayStage)) {
                    wxChannel.setStatusText("待微信绑定");
                } else if ("AUTH_QR".equals(wxDisplayStage)) {
                    wxChannel.setStatusText("待扫码授权");
                } else if ("FREEZED_QR".equals(wxDisplayStage)) {
                    wxChannel.setStatusText("待扫码授权");
                }
            }

            // 如果实名认证失败，覆盖状态文案，并携带原有图片用于回显
            // 但如果 wx_status=N 且 busiOpenError 存在（小程序配置失败），则显示配置失败文案而非实名失败
            boolean wxConfigFailOnly = "N".equals(mo.getWxStatus())
                    && "SUCCESS".equals(mo.getBusiOpenStatus())
                    && StrUtil.isNotBlank(mo.getBusiOpenError());
            if (isWxRealnameFailedStatus(wxApplymentStat) && !wxConfigFailOnly
                    && !"Y".equals(mo.getWxStatus())) {
                wxChannel.setStatusText("实名认证失败");
                wxChannel.setStatusColor("red");

                // 从 payload 中提取原有图片URL，前端用于回显
                MerchantOnboardDetail detail = detailMapper.selectOne(
                    new LambdaQueryWrapper<MerchantOnboardDetail>()
                        .eq(MerchantOnboardDetail::getApplyNo, mo.getApplyNo())
                        .orderByDesc(MerchantOnboardDetail::getVersion)
                        .last("limit 1")
                );
                if (detail != null && StrUtil.isNotBlank(detail.getPayloadJson())) {
                    try {
                        JSONObject payload = JSONObject.parseObject(detail.getPayloadJson());
                        Map<String, String> images = new HashMap<>();
                        images.put("storeHeaderPic", getPayloadString(payload, "storeHeaderPic", "store_header_pic"));
                        images.put("storeIndoorPic", getPayloadString(payload, "storeIndoorPic", "store_indoor_pic"));
                        images.put("legalCertFrontPic", getPayloadString(payload, "legalCertFrontPic", "legal_cert_front_pic"));
                        images.put("legalCertBackPic", getPayloadString(payload, "legalCertBackPic", "legal_cert_back_pic"));
                        wxChannel.setRealnameImages(images);
                    } catch (Exception e) {
                        log.warn("解析微信实名认证失败图片payload异常: applyNo={}, error={}", mo.getApplyNo(), e.getMessage());
                    }
                }
            } else if (wxConfigFailOnly) {
                wxChannel.setStatusText("微信商户绑定失败");
                wxChannel.setStatusColor("red");
            }
        } else {
            log.info("协议未签署，状态接口隐藏支付渠道: applyNo={}, huifuId={}, agreementStatus={}",
                    mo.getApplyNo(), mo.getHuifuId(), mo.getAgreementStatus());
        }
        dto.setWxChannel(wxChannel);

        // 支付宝渠道
        MerchantStatusForUserDTO.ChannelStatusInfo aliChannel = null;
        if (agreementSigned) {
            aliChannel = new MerchantStatusForUserDTO.ChannelStatusInfo(
                    "ALI", "支付宝", mo.getAliStatus(), mo.getAliSubMerId());

            // 如果支付宝状态为R（待实名认证），从本地数据填充实名认证状态
            String aliApplymentStat = mo.getAliApplymentStat();
            String aliRealnameQrcodeUrl = mo.getAliRealnameQrcodeUrl();
            String aliAuthorizeStat = mo.getAliAuthorizeStat();
            if ("R".equals(mo.getAliStatus()) && StrUtil.isNotBlank(aliApplymentStat)) {
                enrichAliRealnameStatus(aliChannel, aliApplymentStat, aliRealnameQrcodeUrl, aliAuthorizeStat);
            }
        }
        dto.setAliChannel(aliChannel);

        dto.setUnionChannel(agreementSigned
                ? new MerchantStatusForUserDTO.ChannelStatusInfo("UNION", "银联二维码", mo.getUnionStatus(), mo.getUnionBankMerCode())
                : null);
        dto.setBankChannel(agreementSigned
                ? new MerchantStatusForUserDTO.ChannelStatusInfo("BANK", "银行卡", mo.getBankStatus(), mo.getBankCardMerCode())
                : null);

        // 计算整体状态（传入本地保存的微信实名状态码）
        calculateOverallStatus(dto, mo, wxApplymentStat);
        dto.setStatusBadgeText(resolveStatusBadgeText(dto.getOverallStatus(), dto.getOverallStatusText(), wxChannel));

        // 构建步骤进度
        dto.setSteps(buildSteps(mo));

        return dto;
    }

    /**
     * 根据微信实名认证的实际状态，设置整体状态的文案和提示
     */
    private void setRealnameOverallTip(MerchantStatusForUserDTO dto, String applymentStat,
                                       String wxRejectReason, String wxAuthorizeStat) {
        // 默认文案
        dto.setOverallStatusText("实名认证中");
        dto.setActionTip("渠道已通过，实名认证处理中");

        // 如果没有实名认证状态，使用默认文案
        if (StrUtil.isBlank(applymentStat)) {
            return;
        }

        switch (applymentStat) {
            case "APPLYMENT_STATE_EDITTING":
                dto.setOverallStatusText("实名认证编辑中");
                dto.setActionTip("实名认证申请处理中，系统将自动刷新状态，请稍候");
                break;
            case "APPLYMENT_STATE_WAITTING_FOR_AUDIT":
                dto.setOverallStatusText("实名认证审核中");
                dto.setActionTip("微信支付正在审核，请耐心等待1~2个工作日");
                break;
            case "APPLYMENT_STATE_WAITTING_FOR_CONFIRM_CONTACT":
                dto.setOverallStatusText("待扫码确认");
                dto.setActionTip("请在下方支付渠道中扫描二维码确认联系信息。扫码确认可能有延迟，如已操作，耐心等待几分钟！");
                break;
            case "APPLYMENT_STATE_WAITTING_FOR_CONFIRM_LEGALPERSON":
                dto.setOverallStatusText("待扫码验证");
                dto.setActionTip("请在下方支付渠道中扫描二维码完成账户验证。账户验证可能有延迟，如已操作，耐心等待几分钟！");
                break;
            case "APPLYMENT_STATE_PASSED":
                if (isWxAuthorizeSuccess(wxAuthorizeStat)) {
                    dto.setOverallStatusText("实名认证成功，待绑定");
                    dto.setActionTip("微信实名认证已完成，系统正在处理微信商户绑定，请稍候");
                } else {
                    dto.setOverallStatusText("待扫码授权");
                    dto.setActionTip("实名认证已通过，请在下方支付渠道中扫描二维码完成授权。认证授权可能有延迟，如已操作，耐心等待几分钟！");
                }
                break;
            case "APPLYMENT_STATE_REJECTED":
                dto.setOverallStatusText("实名认证被驳回");
                dto.setOverallStatusColor("red");
                dto.setActionTip("实名认证被驳回，请重新提交");
                break;
            case "APPLYMENT_STATE_FREEZED":
                dto.setOverallStatusColor("orange");
                if (isAlreadyRegisteredMessage(wxRejectReason)) {
                    if (isWxAuthorizeSuccess(wxAuthorizeStat)) {
                        dto.setOverallStatusText("实名认证成功，待绑定");
                        dto.setActionTip("微信实名认证已完成，系统正在处理微信商户绑定，请稍候");
                    } else {
                        dto.setOverallStatusText("待扫码授权");
                        dto.setActionTip(translateWxRealnameDisplayTip(wxRejectReason) + "。认证授权可能有延迟，如已操作，耐心等待几分钟！");
                    }
                } else {
                    dto.setOverallStatusText("实名认证已冻结");
                    dto.setActionTip(StrUtil.isNotBlank(wxRejectReason)
                            ? translateWxRealnameDisplayTip(wxRejectReason)
                            : "实名认证已冻结，请查看驳回原因后处理");
                }
                break;
            case "APPLYMENT_STATE_CANCELED":
                dto.setOverallStatusText("实名认证审核中");
                dto.setOverallStatusColor("orange");
                dto.setActionTip("微信支付正在审核，请耐心等待1~2个工作日");
                break;
            case "APPLYMENT_STATE_NOAPPLY":
                if (StrUtil.isNotBlank(wxRejectReason)) {
                    // 提交过但失败了
                    dto.setOverallStatusText("实名认证失败");
                    dto.setOverallStatusColor("red");
                    dto.setActionTip(wxRejectReason);
                } else {
                    // 系统尚未提交或正在自动处理中
                    dto.setOverallStatusText("待实名认证");
                    dto.setActionTip("微信渠道已开通，正在自动处理实名认证");
                }
                break;
            default:
                dto.setOverallStatusText("实名认证中");
                dto.setActionTip("渠道已通过，实名认证处理中。认证授权可能有延迟，如已操作，耐心等待几分钟！");
                break;
        }
    }

    private String resolveStatusBadgeText(String overallStatus, String overallStatusText,
                                          MerchantStatusForUserDTO.ChannelStatusInfo wxChannel) {
        if (!"REALNAME_PENDING".equals(overallStatus) || wxChannel == null) {
            return overallStatusText;
        }
        String displayStage = wxChannel.getRealnameDisplayStage();
        if ("LEGALPERSON_QR".equals(displayStage)) {
            return "待实名认证";
        }
        if ("AUDITING".equals(displayStage)) {
            return "微信审核中";
        }
        if ("CONTACT_QR".equals(displayStage)) {
            return "待联系人确认";
        }
        if ("AUTH_QR".equals(displayStage)) {
            return "待扫码授权";
        }
        if ("FREEZED_QR".equals(displayStage)) {
            return "待扫码授权";
        }
        if ("PASSED_WAIT_CONFIG".equals(displayStage)) {
            return "待微信绑定";
        }
        return overallStatusText;
    }

    /**
     * 填充微信实名认证状态信息（从本地数据库读取）
     *
     * @param wxChannel      微信渠道信息
     * @param applymentStat  微信实名认证状态码
     * @param qrcodeUrl      二维码URL（已保存到本地）
     * @param rejectReason   拒绝/冻结原因（API返回的原始提示）
     */
    private void enrichWxRealnameStatus(MerchantStatusForUserDTO.ChannelStatusInfo wxChannel, String applymentStat,
                                        String qrcodeUrl, String qrcodeHash, String rejectReason,
                                        String authorizeStat) {
        if (StrUtil.isBlank(applymentStat)) {
            return;
        }

        try {
            // 设置实名认证状态码
            wxChannel.setRealnameStatus(applymentStat);
            wxChannel.setRealnameQrcodeHash(qrcodeHash);

            // 根据状态设置文案和提示
            switch (applymentStat) {
                case "APPLYMENT_STATE_EDITTING":
                    wxChannel.setRealnameStatusText("编辑中");
                    wxChannel.setRealnameActionTip("申请信息正在编辑，请稍后重试");
                    wxChannel.setRealnameDisplayStage("PROCESSING");
                    wxChannel.setRealnameDisplayText("编辑中");
                    wxChannel.setRealnameDisplayActionTip("申请信息正在编辑，请稍后重试");
                    wxChannel.setNeedScanQrcode(false);
                    break;
                case "APPLYMENT_STATE_WAITTING_FOR_AUDIT":
                    wxChannel.setRealnameStatusText("审核中");
                    wxChannel.setRealnameActionTip("微信支付正在审核，请耐心等待1~2个工作日");
                    wxChannel.setRealnameDisplayStage("AUDITING");
                    wxChannel.setRealnameDisplayText("审核中");
                    wxChannel.setRealnameDisplayActionTip("微信支付正在审核，请耐心等待1~2个工作日");
                    wxChannel.setNeedScanQrcode(false);
                    break;
                case "APPLYMENT_STATE_WAITTING_FOR_CONFIRM_CONTACT":
                    wxChannel.setRealnameStatusText("待确认联系信息");
                    wxChannel.setRealnameActionTip("请使用微信扫描下方二维码确认联系信息。扫码确认可能有延迟，如已操作，耐心等待几分钟！");
                    wxChannel.setRealnameDisplayStage("CONTACT_QR");
                    wxChannel.setRealnameDisplayText("待确认联系信息");
                    wxChannel.setRealnameDisplayActionTip(wxChannel.getRealnameActionTip());
                    wxChannel.setNeedScanQrcode(true);
                    break;
                case "APPLYMENT_STATE_WAITTING_FOR_CONFIRM_LEGALPERSON":
                    wxChannel.setRealnameStatusText("待账户验证");
                    wxChannel.setRealnameActionTip("请使用微信扫描下方二维码完成账户验证。账户验证可能有延迟，如已操作，耐心等待几分钟！");
                    wxChannel.setRealnameDisplayStage("LEGALPERSON_QR");
                    wxChannel.setRealnameDisplayText("待账户验证");
                    wxChannel.setRealnameDisplayActionTip(wxChannel.getRealnameActionTip());
                    wxChannel.setNeedScanQrcode(true);
                    break;
                case "APPLYMENT_STATE_PASSED":
                    if (isWxAuthorizeSuccess(authorizeStat)) {
                        wxChannel.setRealnameStatusText("实名认证成功，待绑定");
                        wxChannel.setRealnameActionTip("微信实名认证已完成，系统正在处理微信商户绑定");
                        wxChannel.setRealnameDisplayStage("PASSED_WAIT_CONFIG");
                        wxChannel.setRealnameDisplayText("实名认证成功，待绑定");
                        wxChannel.setRealnameDisplayActionTip("微信实名认证已完成，系统正在处理微信商户绑定");
                        wxChannel.setNeedScanQrcode(false);
                    } else {
                        wxChannel.setRealnameStatusText("待扫码授权");
                        wxChannel.setRealnameActionTip("请使用微信扫描下方二维码完成授权。认证授权可能有延迟，如已操作，耐心等待几分钟！");
                        wxChannel.setRealnameDisplayStage("AUTH_QR");
                        wxChannel.setRealnameDisplayText("待扫码授权");
                        wxChannel.setRealnameDisplayActionTip(wxChannel.getRealnameActionTip());
                        wxChannel.setNeedScanQrcode(true);
                    }
                    break;
                case "APPLYMENT_STATE_REJECTED":
                    wxChannel.setRealnameStatusText("审核驳回");
                    // 使用API返回的原始拒绝原因
                    if (StrUtil.isNotBlank(rejectReason)) {
                        wxChannel.setRealnameActionTip(translateWxRealnameDisplayTip(rejectReason));
                    } else {
                        wxChannel.setRealnameActionTip("申请被驳回，请重新提交");
                    }
                    wxChannel.setRealnameDisplayStage("FAILED");
                    wxChannel.setRealnameDisplayText("审核驳回");
                    wxChannel.setRealnameDisplayActionTip(wxChannel.getRealnameActionTip());
                    wxChannel.setNeedScanQrcode(false);
                    break;
                case "APPLYMENT_STATE_FREEZED":
                    if (isAlreadyRegisteredMessage(rejectReason)) {
                        if (isWxAuthorizeSuccess(authorizeStat)) {
                            wxChannel.setRealnameStatusText("实名认证成功，待绑定");
                            wxChannel.setRealnameActionTip("微信实名认证已完成，系统正在处理微信商户绑定");
                            wxChannel.setRealnameDisplayStage("PASSED_WAIT_CONFIG");
                            wxChannel.setRealnameDisplayText("实名认证成功，待绑定");
                            wxChannel.setRealnameDisplayActionTip("微信实名认证已完成，系统正在处理微信商户绑定");
                            wxChannel.setNeedScanQrcode(false);
                        } else {
                            wxChannel.setRealnameStatusText("待扫码授权");
                            wxChannel.setRealnameActionTip(translateWxRealnameDisplayTip(rejectReason) + "。认证授权可能有延迟，如已操作，耐心等待几分钟！");
                            wxChannel.setRealnameDisplayStage("FREEZED_QR");
                            wxChannel.setRealnameDisplayText("待扫码授权");
                            wxChannel.setRealnameDisplayActionTip(wxChannel.getRealnameActionTip());
                            wxChannel.setNeedScanQrcode(true);
                        }
                    } else {
                        wxChannel.setRealnameStatusText("已冻结");
                        wxChannel.setRealnameActionTip(StrUtil.isNotBlank(rejectReason)
                                ? translateWxRealnameDisplayTip(rejectReason)
                                : "实名认证已冻结，请查看驳回原因后处理");
                        wxChannel.setRealnameDisplayStage("FROZEN");
                        wxChannel.setRealnameDisplayText("已冻结");
                        wxChannel.setRealnameDisplayActionTip(wxChannel.getRealnameActionTip());
                        wxChannel.setNeedScanQrcode(false);
                    }
                    break;
                case "APPLYMENT_STATE_CANCELED":
                    wxChannel.setRealnameStatusText("审核中");
                    wxChannel.setRealnameActionTip("微信支付正在审核，请耐心等待1~2个工作日");
                    wxChannel.setRealnameDisplayStage("AUDITING");
                    wxChannel.setRealnameDisplayText("审核中");
                    wxChannel.setRealnameDisplayActionTip("微信支付正在审核，请耐心等待1~2个工作日");
                    wxChannel.setNeedScanQrcode(false);
                    break;
                case "APPLYMENT_STATE_NOAPPLY":
                    if (StrUtil.isNotBlank(rejectReason)) {
                        wxChannel.setRealnameStatusText("提交失败");
                        wxChannel.setRealnameActionTip(rejectReason);
                        wxChannel.setRealnameDisplayStage("FAILED");
                        wxChannel.setRealnameDisplayText("提交失败");
                        wxChannel.setRealnameDisplayActionTip(rejectReason);
                        wxChannel.setNeedScanQrcode(false);
                    } else {
                        wxChannel.setRealnameStatusText("未申请");
                        wxChannel.setRealnameActionTip("系统正在自动处理，请稍候");
                        wxChannel.setRealnameDisplayStage("PROCESSING");
                        wxChannel.setRealnameDisplayText("未申请");
                        wxChannel.setRealnameDisplayActionTip("系统正在自动处理，请稍候");
                        wxChannel.setNeedScanQrcode(false);
                    }
                    break;
                default:
                    wxChannel.setRealnameStatusText("处理中");
                    wxChannel.setRealnameActionTip("实名认证处理中，请稍后查询。认证授权可能有延迟，如已操作，耐心等待几分钟！");
                    wxChannel.setRealnameDisplayStage("PROCESSING");
                    wxChannel.setRealnameDisplayText("处理中");
                    wxChannel.setRealnameDisplayActionTip("实名认证处理中，请稍后查询。认证授权可能有延迟，如已操作，耐心等待几分钟！");
                    wxChannel.setNeedScanQrcode(false);
            }

            // 如果需要扫码，拼接完整URL返回前端（数据库存的是相对路径）
            if (Boolean.TRUE.equals(wxChannel.getNeedScanQrcode()) && StrUtil.isNotBlank(qrcodeUrl)) {
                String baseDomain = systemConfigService.getBaseDomain();
                String fileBaseUrl = systemConfigService.getFileBaseUrl();
                if (qrcodeUrl.startsWith("http://localhost") || qrcodeUrl.startsWith("http://127.0.0.1")) {
                    // 带 localhost 的完整 URL，提取路径部分，用 baseDomain 拼接
                    // 例如: http://localhost:9999/api/files/qrcode/... -> /api/files/qrcode/...
                    int pathStart = qrcodeUrl.indexOf("/api/");
                    if (pathStart >= 0) {
                        qrcodeUrl = baseDomain + qrcodeUrl.substring(pathStart);
                    }
                } else if (!qrcodeUrl.startsWith("http")) {
                    // 相对路径，拼接完整 URL
                    qrcodeUrl = fileBaseUrl + "/" + qrcodeUrl;
                }
                wxChannel.setRealnameQrcodeUrl(qrcodeUrl);
            }

            log.info("微信实名认证状态: status={}, statusText={}",
                    applymentStat, wxChannel.getRealnameStatusText());

        } catch (Exception e) {
            log.error("填充微信实名认证状态异常: error={}", e.getMessage(), e);
        }
    }

    // ==================== 商户信息同步接口 ====================

    /**
     * 查询商户详细信息并同步到数据库
     */
    @Override
    public Result<Map<String, Object>> queryAndSyncMerchantBasicdata(String huifuId) {
        log.info("====== 开始查询并同步商户信息: huifuId={} ======", huifuId);

        // 1. 参数校验
        if (StrUtil.isBlank(huifuId)) {
            return Result.error("huifuId不能为空");
        }

        // 2. 调用汇付API查询商户详细信息
        Result<Map<String, Object>> queryResult = MerUtil.queryMerchantBasicdata(huifuId);
        if (queryResult.getCode() != 200) {
            log.warn("查询商户信息失败: huifuId={}, error={}", huifuId, queryResult.getMessage());
            return Result.error("查询失败，请稍后再试：" + queryResult.getMessage());
        }

        Map<String, Object> data = queryResult.getData();
        if (data == null) {
            log.warn("查询商户信息返回空数据: huifuId={}", huifuId);
            return Result.error("查询失败，返回数据为空，请稍后再试");
        }

        // 3. 查询本地商户记录
        MerchantOnboard merchant = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getHuifuId, huifuId)
        );
        if (merchant == null) {
            log.info("本地商户记录不存在，跳过同步，仅返回汇付数据: huifuId={}", huifuId);
            return queryResult;
        }

        // 4. 先同步协议签署状态，协议未签时禁止处理支付渠道
        boolean updated = false;
        String agreementStatus = extractAgreementStatus(data);
        if (StrUtil.isNotBlank(agreementStatus) && !agreementStatus.equals(merchant.getAgreementStatus())) {
            log.info("同步协议状态: {} -> {}", merchant.getAgreementStatus(), agreementStatus);
            merchant.setAgreementStatus(agreementStatus);
            updated = true;
        }
        boolean agreementSigned = isAgreementSignedStatus(merchant.getAgreementStatus());

        // 4.1 协议已签时才同步渠道状态和子商户号
        if (agreementSigned) {
            updated = syncChannelStatus(merchant, data) || updated;
        } else {
            log.info("协议未签署，跳过支付渠道同步: huifuId={}, agreementStatus={}", huifuId, merchant.getAgreementStatus());
        }

        // 4.2 同步结算卡信息到银行卡表
        syncSettlementCardToBankCard(merchant.getUserId(), huifuId, data);

        // 5. 同步商户状态（mer_stat）
        String merStat = StrUtil.toString(data.get("mer_stat"));
        if (StrUtil.isNotBlank(merStat) && !merStat.equals(merchant.getMerStat())) {
            log.info("同步商户状态: {} -> {}", merchant.getMerStat(), merStat);
            merchant.setMerStat(merStat);
            updated = true;
        }

        // 6. 更新整体业务开通状态
        if (agreementSigned) {
            updateOverallBusiStatus(merchant);
        }

        // 7. 保存更新
        if (updated) {
            merchant.setLastQueryTime(new Date());
            merchant.setUpdateTime(new Date());
            onboardMapper.updateById(merchant);
            log.info("商户信息同步完成: huifuId={}", huifuId);

            // 保存查询结果到 detail 表
            saveQueryResult(merchant.getApplyNo(), data);
        } else {
            log.info("商户信息无变化，无需更新: huifuId={}", huifuId);
        }

        // 8. 只有协议已签且微信渠道状态为 R 时，才查询并同步微信实名状态
        if (agreementSigned && "R".equals(merchant.getWxStatus())) {
            // 重新查询最新状态，避免使用过期内存对象打断其他线程中的实名提交流程。
            MerchantOnboard freshCheck = onboardMapper.selectOne(
                new LambdaQueryWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getHuifuId, huifuId)
                    .select(MerchantOnboard::getWxApplymentStat)
            );
            if (freshCheck != null && "TRIGGERING".equals(freshCheck.getWxApplymentStat())) {
                log.info("微信实名认证正在提交中(TRIGGERING)，跳过状态查询: huifuId={}", huifuId);
            } else {
                log.info("微信状态为R（待实名认证），开始查询微信实名状态: huifuId={}", huifuId);
                queryAndSyncWxRealNameAuthStatus(huifuId);
            }
        }

        log.info("====== 查询并同步商户信息完成: huifuId={} ======", huifuId);
        return queryResult;
    }

    /**
     * 同步渠道状态和子商户号
     *
     * @return 是否有更新
     */
    private boolean syncChannelStatus(MerchantOnboard merchant, Map<String, Object> data) {
        if (!isAgreementSignedStatus(merchant.getAgreementStatus())) {
            log.info("协议未签署，syncChannelStatus 跳过: huifuId={}, agreementStatus={}",
                    merchant.getHuifuId(), merchant.getAgreementStatus());
            return false;
        }

        boolean updated = false;
        Long userId = merchant.getUserId();

        // ========== 微信渠道 ==========
        if (hasNotEmptyArray(data, "qry_wx_conf_list")) {
            String currentWxStatus = merchant.getWxStatus();
            // 只有当前状态为 null、P 或 N 时才更新（不覆盖 R 和 Y）
            if (currentWxStatus == null || "P".equals(currentWxStatus) || "N".equals(currentWxStatus)) {
                log.info("同步微信渠道状态: {} -> R（待实名认证）", currentWxStatus);
                merchant.setWxStatus("R");  // 渠道开通成功，待实名认证
                updated = true;
            }
            // 提取并保存微信子商户号
            String wxSubMerId = extractWxSubMerId(data);
            if (StrUtil.isNotBlank(wxSubMerId) && !wxSubMerId.equals(merchant.getWxSubMerId())) {
                log.info("同步微信子商户号: {} -> {}", merchant.getWxSubMerId(), wxSubMerId);
                merchant.setWxSubMerId(wxSubMerId);
                saveChannelAccount(userId, "WX", wxSubMerId, data.get("qry_wx_conf_list"));
                updated = true;
            }
        }

        // ========== 支付宝渠道 ==========
        if (hasNotEmptyArray(data, "qry_ali_conf_list")) {
            String currentAliStatus = merchant.getAliStatus();
            // 只有当前状态为 null、P 或 N 时才更新（支付宝实名状态单独处理，这里只设R）
            if (currentAliStatus == null || "P".equals(currentAliStatus) || "N".equals(currentAliStatus)) {
                log.info("同步支付宝渠道状态: {} -> R（待实名认证）", currentAliStatus);
                merchant.setAliStatus("R");  // 渠道开通成功，待实名认证（支付宝实名接口后续独立开发）
                updated = true;
            }
            // 提取并保存支付宝子商户号
            String aliSubMerId = extractAliSubMerId(data);
            if (StrUtil.isNotBlank(aliSubMerId) && !aliSubMerId.equals(merchant.getAliSubMerId())) {
                log.info("同步支付宝子商户号: {} -> {}", merchant.getAliSubMerId(), aliSubMerId);
                merchant.setAliSubMerId(aliSubMerId);
                saveChannelAccount(userId, "ALI", aliSubMerId, data.get("qry_ali_conf_list"));
                updated = true;
            }
        }

        // ========== 银联渠道（无需实名，只有 bank_mer_code 有值才算开通） ==========
        String unionMerCode = extractUnionMerCode(data);
        if (StrUtil.isNotBlank(unionMerCode)) {
            String currentUnionStatus = merchant.getUnionStatus();
            // 银联不需要实名认证，有商户号直接设为Y
            if (currentUnionStatus == null || "P".equals(currentUnionStatus) || "N".equals(currentUnionStatus)) {
                log.info("同步银联渠道状态: {} -> Y（已开通）", currentUnionStatus);
                merchant.setUnionStatus("Y");
                updated = true;
            }
            // 保存银联商户号
            if (!unionMerCode.equals(merchant.getUnionBankMerCode())) {
                log.info("同步银联商户号: {} -> {}", merchant.getUnionBankMerCode(), unionMerCode);
                merchant.setUnionBankMerCode(unionMerCode);
                saveChannelAccount(userId, "UNION", unionMerCode, data.get("qry_union_conf"));
                updated = true;
            }
        }

        // ========== 银行卡渠道（无需实名，直接设为Y） ==========
        // 只有 bank_mer_code 有值才算开通（qry_bank_card_conf 只有企业商户才有完整数据）
        String bankMerCode = extractBankMerCode(data);
        if (StrUtil.isNotBlank(bankMerCode)) {
            String currentBankStatus = merchant.getBankStatus();
            // 银行卡不需要实名认证，直接设为Y
            if (currentBankStatus == null || "P".equals(currentBankStatus) || "N".equals(currentBankStatus)) {
                log.info("同步银行卡渠道状态: {} -> Y（已开通）", currentBankStatus);
                merchant.setBankStatus("Y");
                updated = true;
            }
            // 保存银行卡商户号
            if (!bankMerCode.equals(merchant.getBankCardMerCode())) {
                log.info("同步银行卡商户号: {} -> {}", merchant.getBankCardMerCode(), bankMerCode);
                merchant.setBankCardMerCode(bankMerCode);
                saveChannelAccount(userId, "BANK", bankMerCode, data.get("qry_bank_card_conf"));
                updated = true;
            }
        }

        return updated;
    }

    private boolean isAgreementSignedStatus(String agreementStatus) {
        return "Y".equals(agreementStatus);
    }

    /**
     * 查询微信实名认证状态并同步到数据库
     */
    @Override
    public Result<Map<String, Object>> queryAndSyncWxRealNameAuthStatus(String huifuId) {
        log.info("====== 开始查询并同步微信实名状态: huifuId={} ======", huifuId);

        // 1. 参数校验
        if (StrUtil.isBlank(huifuId)) {
            return Result.error("huifuId不能为空");
        }

        // 2. 调用汇付API查询微信实名认证状态
        Result<Map<String, Object>> queryResult = MerUtil.wxRealNameAuthQuery(huifuId);
        if (queryResult.getCode() != 200) {
            log.warn("查询微信实名状态失败: huifuId={}, error={}", huifuId, queryResult.getMessage());
            return Result.error("查询失败，请稍后再试：" + queryResult.getMessage());
        }

        Map<String, Object> data = queryResult.getData();
        if (data == null) {
            log.warn("查询微信实名状态返回空数据: huifuId={}", huifuId);
            return Result.error("查询失败，返回数据为空，请稍后再试");
        }

        // 3. 查询本地商户记录
        MerchantOnboard merchant = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getHuifuId, huifuId)
        );
        if (merchant == null) {
            log.info("本地商户记录不存在，跳过同步，仅返回汇付数据: huifuId={}", huifuId);
            return queryResult;
        }

        // 4. 解析实名认证状态
        String applymentStat = StrUtil.toString(data.get("applyment_stat"));
        String authorizeStat = StrUtil.toString(data.get("authorize_stat"));
        String currentWxStatus = merchant.getWxStatus();
        String currentApplymentStat = merchant.getWxApplymentStat();
        boolean ignoredApplymentRegression = false;

        if (shouldIgnoreWxApplymentStatRegression(currentApplymentStat, applymentStat)) {
            log.info("忽略微信实名状态回退: huifuId={}, currentStat={}, incomingStat={}",
                    huifuId, currentApplymentStat, applymentStat);
            applymentStat = currentApplymentStat;
            ignoredApplymentRegression = true;
        }

        log.info("微信实名状态: applyment_stat={}, authorize_stat={}, 当前wx_status={}",
            applymentStat, authorizeStat, currentWxStatus);

        // 5. 根据实名状态更新 wx_status
        String newWxStatus = null;
        String statusReason = null;
        String rejectReason = data.get("reject_reason") != null ? data.get("reject_reason").toString() : null;

        // 特殊处理：FREEZED + 已完成过商家注册，不再自动跳过实名并触发配置，而是保持待用户处理态
        if ("APPLYMENT_STATE_FREEZED".equals(applymentStat) && isAlreadyRegisteredMessage(rejectReason)) {
            newWxStatus = "R";
            statusReason = "实名认证已冻结，待用户处理";
            log.info("检测到微信实名认证已冻结且需用户处理: huifuId={}, applymentStat={}, reject_reason={}",
                    huifuId, applymentStat, rejectReason);
        } else if ("APPLYMENT_STATE_PASSED".equals(applymentStat)) {
            // 审核通过
            if ("1".equals(authorizeStat)) {
                // 已授权 -> 仍需小程序配置，先置 R 等配置回调成功再改 Y
                newWxStatus = "R";
                statusReason = "实名认证通过且已授权，待小程序配置完成";
            } else {
                // 待授权 -> 待实名认证
                newWxStatus = "R";
                statusReason = "实名认证通过，待授权";
            }
        } else if ("APPLYMENT_STATE_REJECTED".equals(applymentStat)) {
            // 审核驳回 -> 失败
            newWxStatus = "R";
            statusReason = "实名认证被驳回";
            if (StrUtil.isNotBlank(rejectReason)) {
                log.warn("微信实名认证被驳回: huifuId={}, reason={}", huifuId, rejectReason);
            }
        } else if ("APPLYMENT_STATE_FREEZED".equals(applymentStat)) {
            // 已冻结 -> 保持 R，等待用户或人工后续处理
            newWxStatus = "R";
            statusReason = "实名认证已冻结";
            if (StrUtil.isNotBlank(rejectReason)) {
                log.warn("微信实名认证已冻结: huifuId={}, reason={}", huifuId, rejectReason);
            }
        } else if ("APPLYMENT_STATE_NOAPPLY".equals(applymentStat)) {
            // 未申请 -> 不更新
            log.info("微信实名认证未申请: huifuId={}", huifuId);
        } else if ("APPLYMENT_STATE_CANCELED".equals(applymentStat)) {
            // 已作废 -> 需要重新申请
            newWxStatus = "R";
            statusReason = "实名认证申请已作废，需重新申请";
            log.warn("微信实名认证已作废: huifuId={}", huifuId);
        } else {
            // 其他状态（审核中、待确认等） -> 保持 R
            newWxStatus = "R";
            statusReason = "实名认证处理中: " + applymentStat;
        }

        boolean updated = false;

        // 保存 reject_reason 到数据库
        // 过滤掉汇付预校验信息（如 store_header_copy 必填校验），这不是实名认证的真实驳回原因
        if (StrUtil.isNotBlank(rejectReason)
                && !isHuifuPreValidationMessage(rejectReason)
                && !rejectReason.equals(merchant.getWxRejectReason())) {
            log.info("更新微信实名拒绝/冻结原因: huifuId={}, reason={}", huifuId, rejectReason);
            merchant.setWxRejectReason(translateWxRealnameError(rejectReason));
            updated = true;
        }

        // 6. 状态更新逻辑：按真实情况更新，失败状态允许降级
        if (newWxStatus != null && !newWxStatus.equals(currentWxStatus)) {
            // 如果当前已是Y（完全开通），只有明确失败的状态（N）才允许降级
            if ("Y".equals(currentWxStatus)) {
                if ("N".equals(newWxStatus)) {
                    log.info("微信实名认证失败/作废，状态降级: {} -> {} ({})", currentWxStatus, newWxStatus, statusReason);
                    merchant.setWxStatus(newWxStatus);
                    updated = true;
                } else {
                    log.info("当前微信状态已是Y（完全开通），不降级到非失败状态: huifuId={}", huifuId);
                }
            } else if ("N".equals(currentWxStatus) && "R".equals(newWxStatus)) {
                // 当前已是N（小程序配置失败），不允许被R覆盖，避免抹掉失败状态
                log.info("当前微信状态为N（配置失败），不回退到R，忽略本次更新: huifuId={}", huifuId);
            } else {
                log.info("更新微信状态: {} -> {} ({})", currentWxStatus, newWxStatus, statusReason);
                merchant.setWxStatus(newWxStatus);
                updated = true;
            }
        }

        // 7. 保存 applyment_stat 到数据库（无论 wx_status 是否变化）
        if (StrUtil.isNotBlank(applymentStat) && !applymentStat.equals(merchant.getWxApplymentStat())) {
            log.info("更新微信实名状态码: {} -> {}", merchant.getWxApplymentStat(), applymentStat);
            merchant.setWxApplymentStat(applymentStat);
            updated = true;
        }

        if (StrUtil.isNotBlank(authorizeStat) && !authorizeStat.equals(merchant.getWxAuthorizeStat())) {
            log.info("更新微信实名认证状态: {} -> {}", merchant.getWxAuthorizeStat(), authorizeStat);
            merchant.setWxAuthorizeStat(authorizeStat);
            updated = true;
        }

        // 8. 处理二维码数据：将Base64转为图片URL并保存到数据库
        String qrcodeData = StrUtil.toString(data.get("qrcode_data"));
        if (ignoredApplymentRegression) {
            log.info("本次微信实名查询结果已被判定为状态回退，忽略二维码更新: huifuId={}", huifuId);
        } else if (StrUtil.isNotBlank(qrcodeData)) {
            try {
                String qrcodeHash = calcQrcodeHash(qrcodeData);
                String qrcodeUrl = saveQrcodeImageIfChanged(merchant, qrcodeData, qrcodeHash);
                if (StrUtil.isNotBlank(qrcodeUrl)) {
                    data.put("qrcode_url", qrcodeUrl);
                    if (!qrcodeUrl.equals(merchant.getWxRealnameQrcodeUrl())
                            || !StrUtil.equals(qrcodeHash, merchant.getWxRealnameQrcodeHash())) {
                        log.info("更新微信实名二维码URL: huifuId={}, url={}, hash={}", huifuId, qrcodeUrl, qrcodeHash);
                        merchant.setWxRealnameQrcodeUrl(qrcodeUrl);
                        merchant.setWxRealnameQrcodeHash(qrcodeHash);
                        updated = true;
                    }
                }
            } catch (Exception e) {
                log.warn("保存二维码图片失败: huifuId={}, error={}", huifuId, e.getMessage());
            }
        }

        merchant.setWxRealnameLastSyncTime(new Date());
        merchant.setUpdateTime(new Date());

        MerchantOnboard triggerMerchant = merchant;

        // 9. 保存更新（保护 TRIGGERING 状态不被查询结果覆盖）
        if (updated) {
            int rows = onboardMapper.update(null,
                new LambdaUpdateWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getId, merchant.getId())
                    .and(w -> w
                        .isNull(MerchantOnboard::getWxApplymentStat)
                        .or().eq(MerchantOnboard::getWxApplymentStat, "")
                        .or().ne(MerchantOnboard::getWxApplymentStat, "TRIGGERING")
                    )
                    .set(MerchantOnboard::getWxStatus, merchant.getWxStatus())
                    .set(MerchantOnboard::getWxApplymentStat, merchant.getWxApplymentStat())
                    .set(MerchantOnboard::getWxRealnameQrcodeUrl, merchant.getWxRealnameQrcodeUrl())
                    .set(MerchantOnboard::getWxRealnameQrcodeHash, merchant.getWxRealnameQrcodeHash())
                    .set(MerchantOnboard::getWxAuthorizeStat, merchant.getWxAuthorizeStat())
                    .set(MerchantOnboard::getWxRejectReason, merchant.getWxRejectReason())
                    .set(MerchantOnboard::getWxRealnameLastSyncTime, merchant.getWxRealnameLastSyncTime())
                    .set(MerchantOnboard::getUpdateTime, merchant.getUpdateTime())
            );

            if (rows == 0) {
                triggerMerchant = null;
                onboardMapper.update(null,
                    new LambdaUpdateWrapper<MerchantOnboard>()
                        .eq(MerchantOnboard::getId, merchant.getId())
                        .set(MerchantOnboard::getWxRealnameLastSyncTime, merchant.getWxRealnameLastSyncTime())
                        .set(MerchantOnboard::getUpdateTime, merchant.getUpdateTime())
                );
                log.info("微信实名状态同步跳过，TRIGGERING 保护生效: huifuId={}", huifuId);
            } else {
                MerchantOnboard freshMerchant = onboardMapper.selectById(merchant.getId());
                if (freshMerchant != null) {
                    triggerMerchant = freshMerchant;
                    updateOverallBusiStatus(freshMerchant);
                    onboardMapper.update(null,
                        new LambdaUpdateWrapper<MerchantOnboard>()
                            .eq(MerchantOnboard::getId, freshMerchant.getId())
                            .and(w -> w
                                .isNull(MerchantOnboard::getWxApplymentStat)
                                .or().eq(MerchantOnboard::getWxApplymentStat, "")
                                .or().ne(MerchantOnboard::getWxApplymentStat, "TRIGGERING")
                            )
                            .set(MerchantOnboard::getBusiOpenStatus, freshMerchant.getBusiOpenStatus())
                            .set(MerchantOnboard::getUpdateTime, new Date())
                    );
                }

                log.info("微信实名状态同步完成: huifuId={}, wx_status={}, applyment_stat={}",
                    huifuId, merchant.getWxStatus(), merchant.getWxApplymentStat());
            }

        } else {
            onboardMapper.update(null,
                new LambdaUpdateWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getId, merchant.getId())
                    .set(MerchantOnboard::getWxRealnameLastSyncTime, merchant.getWxRealnameLastSyncTime())
                    .set(MerchantOnboard::getUpdateTime, merchant.getUpdateTime())
            );
            log.info("微信实名状态无变化: huifuId={}", huifuId);
        }

        // 配置触发与实时查询回包脱钩，只由“当前记录已落库 + 已授权成功 + 幂等锁”决定
        if (shouldTriggerWxConfig(triggerMerchant)) {
            try {
                Result<String> wxConfigResult = tryTriggerWxMerchantConfig(triggerMerchant, "wxRealNameQuery");
                if (wxConfigResult.getCode() != 200) {
                    log.info("微信商户配置未触发或被幂等拦截: huifuId={}, reason={}",
                            huifuId, wxConfigResult.getMessage());
                }
            } catch (Exception e) {
                log.error("自动微信商户配置异常: huifuId={}, error={}", huifuId, e.getMessage(), e);
            }
        }

        log.info("====== 查询并同步微信实名状态完成: huifuId={} ======", huifuId);

        return queryResult;
    }

    private boolean shouldTriggerWxConfig(MerchantOnboard merchant) {
        if (merchant == null) {
            return false;
        }
        if (StrUtil.isBlank(merchant.getHuifuId())) {
            return false;
        }
        if (!"Y".equals(merchant.getAgreementStatus())) {
            return false;
        }
        if (!"R".equals(merchant.getWxStatus())) {
            return false;
        }
        if (!isWxAuthorizeSuccess(merchant.getWxAuthorizeStat())) {
            return false;
        }

        String wxConfigStatus = merchant.getWxConfigStatus();
        return StrUtil.isBlank(wxConfigStatus)
                || "INIT".equals(wxConfigStatus)
                || "FAILED".equals(wxConfigStatus);
    }

    private Result<String> tryTriggerWxMerchantConfig(MerchantOnboard merchant, String source) {
        return tryTriggerWxMerchantConfig(merchant, source, null, null, false);
    }

    @Override
    public Result<String> retryWxMerchantConfig(String merchantType) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error("未登录");
        }
        MerchantOnboard merchant = onboardMapper.selectOne(
            new LambdaQueryWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getUserId, userId)
                .eq(MerchantOnboard::getMerchantType, merchantType)
                .orderByDesc(MerchantOnboard::getId)
                .last("limit 1")
        );
        if (merchant == null) {
            return Result.error("未找到进件记录");
        }
        // 人工重试门槛：除历史允许的 FAILED 外，也放开“卡在 R + INIT/空”的死锁态（58 号问题），
        // 否则兜底任务把状态回滚成 INIT 后前端没有任何人工出口。
        String wxStatus = merchant.getWxStatus();
        String wxConfigStatus = merchant.getWxConfigStatus();
        boolean retriableConfigStatus = StrUtil.isBlank(wxConfigStatus)
                || "INIT".equals(wxConfigStatus)
                || "FAILED".equals(wxConfigStatus);
        boolean retriableWxStatus = "R".equals(wxStatus) || "N".equals(wxStatus);
        if (!retriableConfigStatus || !retriableWxStatus) {
            return Result.error("当前状态不支持重新绑定微信（微信状态=" + wxStatus
                    + "，绑定状态=" + wxConfigStatus + "），绑定进行中请稍后再试");
        }
        // 人工重试是用户显式操作：这里不再用重试次数把出口堵死，而是在重置时清零计数，
        // 让用户获得一次完整的重试预算。自动触发（兜底任务）仍受 WX_CONFIG_MAX_RETRY_COUNT 约束，
        // 因此不会因此产生无限自动重试。
        Integer retryCount = merchant.getWxConfigRetryCount();
        if (retryCount != null && retryCount >= WX_CONFIG_MAX_RETRY_COUNT) {
            log.warn("[微信商户绑定] 人工重试：重置已跑满的重试计数: huifuId={}, wxStatus={}, wxConfigStatus={}, retryCount={}",
                    merchant.getHuifuId(), wxStatus, wxConfigStatus, retryCount);
        }

        int reset = onboardMapper.update(null,
            new LambdaUpdateWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getId, merchant.getId())
                .and(w -> w
                    .isNull(MerchantOnboard::getWxConfigStatus)
                    .or().eq(MerchantOnboard::getWxConfigStatus, "")
                    .or().eq(MerchantOnboard::getWxConfigStatus, "INIT")
                    .or().eq(MerchantOnboard::getWxConfigStatus, "FAILED")
                )
                .and(w -> w
                    .eq(MerchantOnboard::getWxStatus, "R")
                    .or().eq(MerchantOnboard::getWxStatus, "N")
                )
                .set(MerchantOnboard::getWxStatus, "R")
                .set(MerchantOnboard::getWxConfigRetryCount, 0)
                .set(MerchantOnboard::getWxConfigError, null)
                .set(MerchantOnboard::getBusiOpenError, null)
                .set(MerchantOnboard::getUpdateTime, new Date())
        );
        if (reset == 0) {
            MerchantOnboard latest = onboardMapper.selectById(merchant.getId());
            return Result.error("状态已变更，请刷新页面后重试（当前微信状态="
                    + (latest != null ? latest.getWxStatus() : null)
                    + "，绑定状态=" + (latest != null ? latest.getWxConfigStatus() : null) + "）");
        }

        MerchantOnboard fresh = onboardMapper.selectById(merchant.getId());
        return tryTriggerWxMerchantConfig(fresh, "manual-retry", null, null, true);
    }

    private Result<String> tryTriggerWxMerchantConfig(MerchantOnboard merchant, String source,
                                                      String feeType, String wxAppletAppId,
                                                      boolean allowManualRetry) {
        if (merchant == null || merchant.getId() == null) {
            return Result.error("商户记录不存在");
        }
        if (StrUtil.isBlank(merchant.getHuifuId())) {
            return Result.error("商户未完成进件，缺少汇付客户ID");
        }

        Date now = new Date();
        LambdaUpdateWrapper<MerchantOnboard> updateWrapper = new LambdaUpdateWrapper<MerchantOnboard>()
                .eq(MerchantOnboard::getId, merchant.getId())
                .set(MerchantOnboard::getWxConfigStatus, "TRIGGERING")
                .set(MerchantOnboard::getWxConfigTriggerTime, now)
                .set(MerchantOnboard::getWxConfigError, null)
                .set(MerchantOnboard::getUpdateTime, now);

        if (allowManualRetry) {
            // 人工触发（用户在页面上点击配置/重新绑定）：清零已有计数并把本次记为第 1 次，
            // 保证人工重绑后仍有完整的自动兜底预算，避免“计数跑满 → 人工入口失效”的死锁。
            updateWrapper.set(MerchantOnboard::getWxConfigRetryCount, 1);
            updateWrapper.and(w -> w
                    .eq(MerchantOnboard::getWxStatus, "R")
                    .or().eq(MerchantOnboard::getWxStatus, "N"));
            updateWrapper.and(w -> w
                    .isNull(MerchantOnboard::getWxConfigStatus)
                    .or().eq(MerchantOnboard::getWxConfigStatus, "")
                    .or().eq(MerchantOnboard::getWxConfigStatus, "INIT")
                    .or().eq(MerchantOnboard::getWxConfigStatus, "FAILED"));
        } else {
            // 自动触发（实名同步/兜底任务）：仍受最大重试次数约束，且每触发一次计数 +1，
            // 计数跑满后由兜底任务写终态，不会无限重试。
            updateWrapper.apply("ifnull(wx_config_retry_count,0) < {0}", WX_CONFIG_MAX_RETRY_COUNT);
            updateWrapper.setSql("wx_config_retry_count = ifnull(wx_config_retry_count,0) + 1");
            updateWrapper.eq(MerchantOnboard::getWxStatus, "R");
            updateWrapper.and(w -> w
                    .isNull(MerchantOnboard::getWxConfigStatus)
                    .or().eq(MerchantOnboard::getWxConfigStatus, "")
                    .or().eq(MerchantOnboard::getWxConfigStatus, "INIT")
                    .or().eq(MerchantOnboard::getWxConfigStatus, "FAILED"));
        }

        int affected = onboardMapper.update(null, updateWrapper);
        if (affected == 0) {
            log.info("微信商户配置跳过: huifuId={}, source={}, wxConfigStatus={}, retryCount={}",
                    merchant.getHuifuId(), source, merchant.getWxConfigStatus(), merchant.getWxConfigRetryCount());
            return Result.error("微信商户配置已触发或不满足重试条件");
        }

        Result<String> result;
        try {
            result = executeWxMerchantConfigRequest(merchant, feeType, wxAppletAppId);
        } catch (Exception e) {
            log.error("微信商户配置调用抛异常：huifuId={}, source={}, error={}",
                    merchant.getHuifuId(), source, e.getMessage(), e);
            MerchantOnboard fresh = onboardMapper.selectById(merchant.getId());
            int retryCount = fresh != null && fresh.getWxConfigRetryCount() != null
                    ? fresh.getWxConfigRetryCount() : 0;
            boolean exhausted = retryCount >= WX_CONFIG_MAX_RETRY_COUNT;
            String errorMsg = "绑定调用异常：" + (e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());

            LambdaUpdateWrapper<MerchantOnboard> uw = new LambdaUpdateWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getId, merchant.getId())
                    .eq(MerchantOnboard::getWxConfigStatus, "TRIGGERING")
                    .set(MerchantOnboard::getUpdateTime, new Date());
            if (exhausted) {
                uw.set(MerchantOnboard::getWxStatus, "N")
                  .set(MerchantOnboard::getWxConfigStatus, "FAILED")
                  .set(MerchantOnboard::getWxConfigError, errorMsg)
                  .set(MerchantOnboard::getBusiOpenError, errorMsg);
            } else {
                uw.set(MerchantOnboard::getWxConfigStatus, "INIT")
                  .set(MerchantOnboard::getWxConfigError, null)
                  .set(MerchantOnboard::getBusiOpenError, null);
            }
            onboardMapper.update(null, uw);
            return Result.error("微信商户配置调用异常：" + e.getMessage());
        }

        if (result.getCode() != 200) {
            String errorMsg = translateWxConfigError(result.getMessage());
            MerchantOnboard fresh = onboardMapper.selectById(merchant.getId());
            int retryCount = fresh != null && fresh.getWxConfigRetryCount() != null
                    ? fresh.getWxConfigRetryCount() : 0;
            boolean exhausted = retryCount >= WX_CONFIG_MAX_RETRY_COUNT;

            LambdaUpdateWrapper<MerchantOnboard> uw = new LambdaUpdateWrapper<MerchantOnboard>()
                    .eq(MerchantOnboard::getId, merchant.getId())
                    .eq(MerchantOnboard::getWxConfigStatus, "TRIGGERING")
                    .set(MerchantOnboard::getUpdateTime, new Date());
            if (exhausted) {
                uw.set(MerchantOnboard::getWxStatus, "N")
                  .set(MerchantOnboard::getWxConfigStatus, "FAILED")
                  .set(MerchantOnboard::getWxConfigError, errorMsg)
                  .set(MerchantOnboard::getBusiOpenError, errorMsg);
            } else {
                uw.set(MerchantOnboard::getWxConfigStatus, "INIT")
                  .set(MerchantOnboard::getWxConfigError, null)
                  .set(MerchantOnboard::getBusiOpenError, null);
            }
            onboardMapper.update(null, uw);
            log.warn("微信商户配置同步请求失败: huifuId={}, source={}, retryCount={}, exhausted={}, error={}",
                    merchant.getHuifuId(), source, retryCount, exhausted, result.getMessage());
        }
        return result;
    }

    private String calcQrcodeHash(String base64Data) {
        return DigestUtil.sha256Hex(base64Data);
    }

    private String saveQrcodeImageIfChanged(MerchantOnboard merchant, String base64Data, String qrcodeHash) {
        if (merchant != null
                && StrUtil.equals(qrcodeHash, merchant.getWxRealnameQrcodeHash())
                && StrUtil.isNotBlank(merchant.getWxRealnameQrcodeUrl())) {
            return merchant.getWxRealnameQrcodeUrl();
        }
        return saveQrcodeImage(base64Data, merchant != null ? merchant.getHuifuId() : null, qrcodeHash);
    }

    /**
     * 保存二维码图片（Base64转文件）
     *
     * @param base64Data Base64编码的图片数据
     * @param huifuId    汇付客户ID（用于文件命名）
     * @return 图片访问URL
     */
    private String saveQrcodeImage(String base64Data, String huifuId, String qrcodeHash) {
        try {
            // 1. 解码Base64数据
            byte[] imageBytes = Base64.getDecoder().decode(base64Data);

            // 2. 相同二维码内容使用稳定文件名，避免前端因 URL 变化闪屏
            String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
            String safeHuifuId = StrUtil.blankToDefault(huifuId, "unknown");
            String shortHash = StrUtil.isNotBlank(qrcodeHash)
                    ? qrcodeHash.substring(0, Math.min(16, qrcodeHash.length()))
                    : String.valueOf(System.currentTimeMillis());
            String fileName = safeHuifuId + "_wx_realname_" + shortHash + ".jpg";

            Path uploadBasePath = Paths.get(localFileConfig.getUploadPath());
            Path storagePath = uploadBasePath.resolve("qrcode").resolve(datePath).resolve(fileName);

            // 3. 确保目录存在
            Files.createDirectories(storagePath.getParent());

            // 4. 写入文件
            Files.write(storagePath, imageBytes);

            // 5. 构建相对路径（数据库只存相对路径，返回前端时再拼接完整URL）
            String relativePath = storagePath.toString().replace(uploadBasePath.toString(), "").replace("\\", "/");
            if (relativePath.startsWith("/")) {
                relativePath = relativePath.substring(1);
            }

            return relativePath;
        } catch (Exception e) {
            log.error("保存二维码图片异常: huifuId={}, error={}", huifuId, e.getMessage(), e);
            return null;
        }
    }

    /**
     * 同步结算卡信息到银行卡表
     * 解析汇付返回的 qry_cash_card_info_list，将结算卡信息同步到 user_bank_card 表
     *
     * @param userId  用户ID
     * @param huifuId 汇付商户号
     * @param data    汇付返回的商户信息
     */
    private void syncSettlementCardToBankCard(Long userId, String huifuId, Map<String, Object> data) {
        try {
            log.info("开始同步结算卡信息: userId={}, huifuId={}", userId, huifuId);

            // 获取 qry_cash_card_info_list 字段
            Object cashCardInfoObj = data.get("qry_cash_card_info_list");
            if (cashCardInfoObj == null) {
                log.info("汇付返回数据中无 qry_cash_card_info_list，跳过同步: huifuId={}", huifuId);
                return;
            }

            // 解析 JSON 字符串
            String cashCardInfoStr = cashCardInfoObj.toString();
            if (StrUtil.isBlank(cashCardInfoStr) || "[]".equals(cashCardInfoStr)) {
                log.info("qry_cash_card_info_list 为空，跳过同步: huifuId={}", huifuId);
                return;
            }

            JSONArray cardInfoArray = JSON.parseArray(cashCardInfoStr);
            if (cardInfoArray == null || cardInfoArray.isEmpty()) {
                log.info("qry_cash_card_info_list 解析为空数组，跳过同步: huifuId={}", huifuId);
                return;
            }

            // 遍历结算卡列表
            for (int i = 0; i < cardInfoArray.size(); i++) {
                JSONObject cardInfo = cardInfoArray.getJSONObject(i);
                if (cardInfo == null) {
                    continue;
                }

                String cardNo = cardInfo.getString("card_no");
                String cardName = cardInfo.getString("card_name");
                // 清理银行名称：去掉换行符和括号内容
                String bankNameRaw = cardInfo.getString("bank_name");
                String bankName = StrUtil.isBlank(bankNameRaw) ? "" :
                        bankNameRaw.replaceAll("[\\n\\r]", "").replaceAll("[（(][^）)]*[）)]", "").trim();
                String tokenNo = cardInfo.getString("token_no");

                if (StrUtil.isBlank(cardNo)) {
                    log.warn("结算卡信息缺少卡号，跳过: index={}", i);
                    continue;
                }

                log.info("解析到结算卡: cardNo={}, cardName={}, bankName={}, tokenNo={}",
                        maskCardNumber(cardNo), cardName, bankName, tokenNo);

                // 查询是否已存在该银行卡
                BankCard existingCard = bankCardMapper.selectOne(
                        new LambdaQueryWrapper<BankCard>()
                                .eq(BankCard::getUserId, userId)
                                .eq(BankCard::getCardNumber, cardNo)
                                .eq(BankCard::getStatus, 1)
                                .last("limit 1")
                );

                // 本次业务要求：进件同步的结算卡必须成为默认银行卡
                bankCardMapper.clearDefaultByUserId(userId);

                if (existingCard != null) {
                    if (StrUtil.isNotBlank(tokenNo) && !tokenNo.equals(existingCard.getTokenNo())) {
                        existingCard.setTokenNo(tokenNo);
                    }
                    if (StrUtil.isNotBlank(huifuId) && !huifuId.equals(existingCard.getHuifuId())) {
                        existingCard.setHuifuId(huifuId);
                    }
                    if (StrUtil.isNotBlank(bankName) && !bankName.equals(existingCard.getBankName())) {
                        existingCard.setBankName(bankName);
                    }
                    if (StrUtil.isNotBlank(cardName) && !cardName.equals(existingCard.getCardHolder())) {
                        existingCard.setCardHolder(cardName);
                    }
                    existingCard.setIsDefault(1);
                    existingCard.setUpdateTime(java.time.LocalDateTime.now());
                    bankCardMapper.updateById(existingCard);
                    log.info("更新银行卡并设为默认: cardId={}, cardNo={}", existingCard.getId(), maskCardNumber(cardNo));
                } else {
                    // 创建新的银行卡记录
                    BankCard newCard = new BankCard();
                    newCard.setUserId(userId);
                    newCard.setCardNumber(cardNo);
                    newCard.setCardHolder(cardName);
                    newCard.setBankName(bankName);
                    newCard.setTokenNo(tokenNo);
                    newCard.setHuifuId(huifuId);
                    newCard.setStatus(1);
                    newCard.setIsDefault(1);
                    newCard.setCreateTime(java.time.LocalDateTime.now());
                    newCard.setUpdateTime(java.time.LocalDateTime.now());

                    bankCardMapper.insert(newCard);
                    log.info("创建新银行卡记录并设为默认: cardId={}, cardNo={}, isDefault={}",
                            newCard.getId(), maskCardNumber(cardNo), newCard.getIsDefault());
                }
            }

            log.info("同步结算卡信息完成: userId={}, huifuId={}", userId, huifuId);

        } catch (Exception e) {
            log.error("同步结算卡信息异常: userId={}, huifuId={}, error={}", userId, huifuId, e.getMessage(), e);
            // 不抛出异常，避免影响主流程
        }
    }

    /**
     * 脱敏银行卡号（只显示前4位和后4位）
     */
    private String maskCardNumber(String cardNo) {
        if (StrUtil.isBlank(cardNo) || cardNo.length() <= 8) {
            return "****";
        }
        return cardNo.substring(0, 4) + "****" + cardNo.substring(cardNo.length() - 4);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<String> modifyMerchant(EnterpriseMerchantRequest request, String type) {
        log.info("开始处理商户信息修改: type={}, huifuId={}", type, request.getHuifuId());

        // 1. 参数校验
        if (StrUtil.isBlank(request.getHuifuId())) {
            return Result.error("汇付ID不能为空");
        }
        if (StrUtil.isBlank(type)) {
            return Result.error("商户类型不能为空");
        }

        // 2. 查询现有商户记录（同步部分获取 userId，异步线程无 SecurityContext）
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        MerchantOnboard merchant = onboardMapper.selectOne(
                new LambdaQueryWrapper<MerchantOnboard>()
                        .eq(MerchantOnboard::getUserId, userId)
                        .orderByDesc(MerchantOnboard::getCreateTime)
                        .last("LIMIT 1"));

        if (merchant == null) {
            return Result.error("未找到商户记录");
        }

        // 3. 校验状态：只有 REJECTED、SUPPLEMENTING 或 busiOpenStatus=FAILED 才能修改
        boolean canModify = merchant.canSupplement() ||
                "FAILED".equals(merchant.getBusiOpenStatus());

        if (!canModify) {
            return Result.error("当前状态不支持修改，状态：" + merchant.getStatus() +
                    "，业务开通状态：" + merchant.getBusiOpenStatus());
        }

        // 4. 校验 huifuId 一致性
        if (!request.getHuifuId().equals(merchant.getHuifuId())) {
            return Result.error("汇付ID不匹配");
        }

        // 5. 从 EnterpriseMerchantRequest 构建 MerchantModifyRequest
        MerchantModifyRequest modifyRequest = buildModifyRequest(request, merchant);

        // 6. 设置必填参数
        String reqSeqId = "MOD" + IdUtil.getSnowflakeNextIdStr();
        String reqDate = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        modifyRequest.setReqSeqId(reqSeqId);
        modifyRequest.setReqDate(reqDate);
        modifyRequest.setUpperHuifuId(paymentChannelConfigService.getMerchantNo());

        // 7. 设置异步通知地址
        modifyRequest.setAsyncReturnUrl(systemConfigService.getApiBaseUrl() + "/callback/merchant/onboard/notify/basicdata");

        // 8. 商户已在汇付端注册（有huifuId），修改时必须提供协议信息和签约人信息
        if (StrUtil.isNotBlank(merchant.getHuifuId())) {
            // 协议信息
            JSONObject agreementInfo = new JSONObject();
            agreementInfo.put("agreement_type", "0"); // 电子协议
            agreementInfo.put("message_send_type", "0"); // 短信发送类型
            modifyRequest.setAgreementInfo(agreementInfo.toJSONString());

            // 构建签约人信息
            JSONObject signUserInfo = new JSONObject();
            signUserInfo.put("type", "LEGAL");
            signUserInfo.put("name", modifyRequest.getLegalName());
            signUserInfo.put("cert_no", modifyRequest.getLegalCertNo());
            signUserInfo.put("mobile_no", modifyRequest.getLegalMobileNo());
            modifyRequest.setSignUserInfo(signUserInfo.toJSONString());

            log.info("商户已在汇付端注册，自动添加agreement_info: {}, sign_user_info: {}, legalMobileNo={}",
                    agreementInfo.toJSONString(), signUserInfo.toJSONString(), modifyRequest.getLegalMobileNo());
        }

        // === 同步部分：更新状态为 PENDING，保存 detail，立即返回 ===
        merchant.setStatus(MerchantOnboardStateMachineService.STATUS_PENDING);
        merchant.setRejectReason(null);
        merchant.setRejectReasonCode(null);
        merchant.setBusiOpenError(null);
        merchant.setUpdateTime(new Date());
        LambdaUpdateWrapper<MerchantOnboard> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(MerchantOnboard::getId, merchant.getId())
                .set(MerchantOnboard::getStatus, MerchantOnboardStateMachineService.STATUS_PENDING)
                .set(MerchantOnboard::getRejectReason, null)
                .set(MerchantOnboard::getRejectReasonCode, null)
                .set(MerchantOnboard::getBusiOpenError, null)
                .set(MerchantOnboard::getUpdateTime, merchant.getUpdateTime());
        onboardMapper.update(null, updateWrapper);

        // 更新 detail 表（编辑模式保存完整的 request 数据）
        MerchantOnboardDetail existingDetail = detailMapper.selectOne(
                new LambdaQueryWrapper<MerchantOnboardDetail>()
                        .eq(MerchantOnboardDetail::getApplyNo, merchant.getApplyNo())
                        .orderByDesc(MerchantOnboardDetail::getVersion)
                        .last("LIMIT 1"));
        if (existingDetail != null) {
            existingDetail.setPayloadJson(JSONUtil.toJsonStr(request));
            detailMapper.updateById(existingDetail);
        }

        // === 异步部分：在新线程中调用汇付修改 API ===
        final String applyNo = merchant.getApplyNo();
        final String huifuId = merchant.getHuifuId();
        final Long merchantUserId = merchant.getUserId();
        asyncExecutor.execute(() -> {
            try {
                long startTime = System.currentTimeMillis();
                Result<String> result = MerUtil.merchantBasicdataModifyV2(modifyRequest, type);
                logApiRequest("merchantBasicdataModify", applyNo, huifuId, merchantUserId,
                        JSON.toJSONString(modifyRequest), result, startTime);
                if (result.getCode() != 200) {
                    throw new RuntimeException(result.getMessage());
                }

                JSONObject responseObj = JSONObject.parseObject(result.getData());
                String respCode = responseObj.getString("resp_code");
                String respDesc = responseObj.getString("resp_desc");

                // 更新 detail 结果
                if (existingDetail != null) {
                    detailMapper.update(null,
                            new LambdaUpdateWrapper<MerchantOnboardDetail>()
                                    .eq(MerchantOnboardDetail::getApplyNo, applyNo)
                                    .set(MerchantOnboardDetail::getResultJson, result.getData()));
                }

                if ("00000000".equals(respCode)) {
                    // 同步修改成功
                    Date now = new Date();
                    onboardMapper.update(null,
                            new LambdaUpdateWrapper<MerchantOnboard>()
                                    .eq(MerchantOnboard::getApplyNo, applyNo)
                                    .set(MerchantOnboard::getStatus, MerchantOnboardStateMachineService.STATUS_APPROVED)
                                    .set(MerchantOnboard::getUpdateTime, now));
                    log.info("商户信息修改成功（同步）: huifuId={}", huifuId);

                    // 修改成功后自动触发业务开通
                    try {
                        log.info("商户信息修改成功，自动触发业务开通: applyNo={}, huifuId={}", applyNo, huifuId);
                        Result<String> busiResult = openMerchantBusi(merchantUserId, huifuId, null);
                        if (busiResult.getCode() != 200) {
                            log.warn("自动业务开通失败: {}", busiResult.getMessage());
                        }
                    } catch (Exception e) {
                        log.error("自动业务开通异常: applyNo={}, error={}", applyNo, e.getMessage(), e);
                    }
                } else if ("90000000".equals(respCode)) {
                    // 异步处理中，保持 PENDING 状态，启动轮询
                    log.info("商户信息修改提交成功，等待审核: huifuId={}", huifuId);
                    pollOnboardStatus(huifuId, applyNo);
                } else {
                    // 修改失败
                    log.error("商户信息修改失败: respCode={}, respDesc={}", respCode, respDesc);
                    Date now = new Date();
                    onboardMapper.update(null,
                            new LambdaUpdateWrapper<MerchantOnboard>()
                                    .eq(MerchantOnboard::getApplyNo, applyNo)
                                    .set(MerchantOnboard::getStatus, MerchantOnboardStateMachineService.STATUS_REJECTED)
                                    .set(MerchantOnboard::getRejectReason, "修改失败：" + respDesc)
                                    .set(MerchantOnboard::getUpdateTime, now));
                }
            } catch (Exception e) {
                log.error("异步提交商户修改失败: applyNo={}, error={}", applyNo, e.getMessage(), e);
                Date now = new Date();
                onboardMapper.update(null,
                        new LambdaUpdateWrapper<MerchantOnboard>()
                                .eq(MerchantOnboard::getApplyNo, applyNo)
                                .set(MerchantOnboard::getStatus, MerchantOnboardStateMachineService.STATUS_REJECTED)
                                .set(MerchantOnboard::getRejectReason, "提交汇付失败: " + e.getMessage())
                                .set(MerchantOnboard::getUpdateTime, now));
            }
        });

        return Result.success("修改提交成功，等待处理");
    }

    /**
     * 从 EnterpriseMerchantRequest 构建 MerchantModifyRequest
     */
    private MerchantModifyRequest buildModifyRequest(EnterpriseMerchantRequest request, MerchantOnboard merchant) {
        MerchantModifyRequest modifyRequest = new MerchantModifyRequest();

        // 必填字段
        modifyRequest.setHuifuId(request.getHuifuId());

        // 基本信息
        modifyRequest.setRegName(request.getRegName());
        modifyRequest.setShortName(request.getShortName());
        modifyRequest.setReceiptName(request.getReceiptName());
        modifyRequest.setMerEnName(request.getMerEnName());
        modifyRequest.setEntType(request.getEntType());
        modifyRequest.setMcc(request.getMcc());

        // 营业执照信息
        modifyRequest.setLicenseType(request.getLicenseType());
        modifyRequest.setLicenseCode(request.getLicenseCode());
        modifyRequest.setLicenseValidityType(request.getLicenseValidityType());
        modifyRequest.setLicenseBeginDate(request.getLicenseBeginDate());
        modifyRequest.setLicenseEndDate(request.getLicenseEndDate());
        modifyRequest.setLicensePic(request.getLicensePic());

        // 注册信息
        modifyRequest.setRegProvId(request.getRegProvId());
        modifyRequest.setRegAreaId(request.getRegAreaId());
        modifyRequest.setRegDistrictId(request.getRegDistrictId());
        modifyRequest.setRegDetail(request.getRegDetail());
        modifyRequest.setRegCapital(request.getRegCapital());
        modifyRequest.setBusinessScope(request.getBusinessScope());
        modifyRequest.setFoundDate(request.getFoundDate());

        // 经营地址
        modifyRequest.setProvId(request.getProvId());
        modifyRequest.setAreaId(request.getAreaId());
        modifyRequest.setDistrictId(request.getDistrictId());
        modifyRequest.setDetailAddr(request.getDetailAddr());

        // 法人信息
        modifyRequest.setLegalName(request.getLegalName());
        modifyRequest.setLegalCertType(request.getLegalCertType());
        modifyRequest.setLegalCertNo(request.getLegalCertNo());
        modifyRequest.setLegalCertValidityType(request.getLegalCertValidityType());
        modifyRequest.setLegalCertBeginDate(request.getLegalCertBeginDate());
        modifyRequest.setLegalCertEndDate(request.getLegalCertEndDate());
        modifyRequest.setLegalAddr(request.getLegalAddr());
        modifyRequest.setLegalMobileNo(request.getLegalMobileNo());
        modifyRequest.setLegalCertFrontPic(request.getLegalCertFrontPic());
        modifyRequest.setLegalCertBackPic(request.getLegalCertBackPic());

        // 联系人信息
        modifyRequest.setContactName(request.getContactName());
        modifyRequest.setContactEmail(request.getContactEmail());
        modifyRequest.setServicePhone(request.getServicePhone());
        modifyRequest.setContactMobileNo(request.getContactMobileNo());

        // 结算卡信息
        modifyRequest.setCardInfo(request.getCardInfo());

        // 结算配置与取现配置
        modifyRequest.setSettleConfig(request.getSettleConfig());
        modifyRequest.setCashConfig(request.getCashConfig());

        // 图片资料
        modifyRequest.setStoreHeaderPic(request.getStoreHeaderPic());
        modifyRequest.setStoreIndoorPic(request.getStoreIndoorPic());
        modifyRequest.setStoreCashierDeskPic(request.getStoreCashierDeskPic());
        modifyRequest.setSettleCardFrontPic(request.getSettleCardFrontPic());
        modifyRequest.setSettleCertFrontPic(request.getSettleCertFrontPic());
        modifyRequest.setSettleCertBackPic(request.getSettleCertBackPic());
        modifyRequest.setAuthEntrustPic(request.getAuthEntrustPic());
        modifyRequest.setRegAcctPic(request.getRegAcctPic());

        // 基本存款账户编号
        modifyRequest.setOpenLicenceNo(request.getOpenLicenceNo());

        return modifyRequest;
    }

    /**
     * 判断是否是需要扫码的状态（待确认/已冻结）
     */
    private boolean isNeedScanQrcodeStatus(String applymentStat) {
        return "APPLYMENT_STATE_WAITTING_FOR_CONFIRM_CONTACT".equals(applymentStat)
                || "APPLYMENT_STATE_WAITTING_FOR_CONFIRM_LEGALPERSON".equals(applymentStat)
                || "APPLYMENT_STATE_FREEZED".equals(applymentStat);
    }

    /**
     * 绑定状态是否处于“可以重新开始绑定”的状态：空 / INIT / FAILED。
     * TRIGGERING（正在绑定）与 SUCCESS 不允许重绑。
     */
    private boolean isWxConfigStatusRetryable(String wxConfigStatus) {
        return StrUtil.isBlank(wxConfigStatus)
                || "INIT".equals(wxConfigStatus)
                || "FAILED".equals(wxConfigStatus);
    }

    /**
     * 微信商户绑定是否允许人工重新绑定（与 {@link #retryWxMerchantConfig(String)} 的准入条件保持一致）。
     *
     * <p>1) 绑定状态必须处于可重新开始的状态（空 / INIT / FAILED），TRIGGERING（进行中）与 SUCCESS 不允许；
     * 2) wxStatus=N（明确失败）即可重试；3) wxStatus=R 时必须是“绑定卡死”判定成立才允许。</p>
     */
    private boolean isWxConfigRetryable(MerchantOnboard mo) {
        if (mo == null || !isWxConfigStatusRetryable(mo.getWxConfigStatus())) {
            return false;
        }
        if ("N".equals(mo.getWxStatus())) {
            return true;
        }
        return isWxConfigStalledForRetry(mo);
    }

    /**
     * 绑定是否卡死：R（等绑定）+ 可重绑状态，并且要么已明确失败（FAILED + 有错误文案），
     * 要么曾触发过绑定且超过卡死阈值仍未推进（对应兜底任务把 TRIGGERING 回滚成 INIT 的死锁态）。
     * TRIGGERING/SUCCESS 一律不算卡死，避免正常进行中的记录被误判。
     */
    private boolean isWxConfigStalledForRetry(MerchantOnboard mo) {
        if (mo == null || !"R".equals(mo.getWxStatus())
                || !isWxConfigStatusRetryable(mo.getWxConfigStatus())) {
            return false;
        }
        if ("FAILED".equals(mo.getWxConfigStatus()) && StrUtil.isNotBlank(mo.getBusiOpenError())) {
            return true;
        }
        Date triggerTime = mo.getWxConfigTriggerTime();
        if (triggerTime == null) {
            return false;
        }
        return System.currentTimeMillis() - triggerTime.getTime()
                >= MerchantOnboardWxConfigConstants.WX_CONFIG_STALE_THRESHOLD_MS;
    }

    /**
     * 判断是否为实名认证失败状态
     */
    private boolean isWxRealnameFailedStatus(String applymentStat) {
        return "APPLYMENT_STATE_REJECTED".equals(applymentStat);
        // CANCELED 移除：该状态通常是瞬态（Huifu自动作废旧申请后会重新触发），不视为实名失败
        // FREEZED 移除：该状态需要扫码授权，应走 REALNAME_PENDING 分支展示二维码
    }

    /**
     * 转换微信商户配置失败原因为用户友好文案
     */
    private String translateWxConfigError(String rawError) {
        if (StrUtil.isBlank(rawError)) return "微信商户绑定失败";
        if (rawError.contains("APPID认证主体") || rawError.contains("主体不一致")) {
            return "该APPID认证主体与特约商户、所属渠道商或服务商主体不一致，请检查后再试";
        }
        return rawError;
    }

    /**
     * 转换微信实名认证失败原因为用户友好文案
     */
    private String translateWxRealnameError(String rawError) {
        if (StrUtil.isBlank(rawError)) return "实名认证提交失败";
        if (rawError.contains("store_header_copy") || rawError.contains("门店门头照片")) {
            return "门店门头照片上传失败，请重新上传门头照片后提交";
        }
        return rawError;
    }

    private String translateWxRealnameDisplayTip(String rawTip) {
        if (StrUtil.isBlank(rawTip)) {
            return rawTip;
        }
        if ("该主体已完成过商家注册，无需重复注册，请撤销该申请单并联系管理员进行商户号授权".equals(rawTip)) {
            return "请扫码授权商户号即可完成开通";
        }
        return rawTip;
    }

    /**
     * 判断 reject_reason 是否提示已完成过商家注册（无需重复注册）
     */
    private boolean isAlreadyRegisteredMessage(String rejectReason) {
        if (StrUtil.isBlank(rejectReason)) {
            return false;
        }
        return rejectReason.contains("已完成过商家注册")
                || rejectReason.contains("已完成过入驻")
                || rejectReason.contains("无需重复注册");
    }

    private boolean isWxAuthorizeSuccess(String wxAuthorizeStat) {
        return "1".equals(wxAuthorizeStat);
    }

    /**
     * 判断是否为汇付/微信预校验信息（非实名认证真实驳回原因）
     * 这类信息是业务开通时微信的初始状态报告，实名认证尚未提交，不应作为失败原因展示给用户
     */
    private boolean isHuifuPreValidationMessage(String reason) {
        if (StrUtil.isBlank(reason)) return false;
        return reason.contains("必填性规则校验失败");
    }

    /**
     * 判断微信实名认证是否正在进行中（不应重复触发）
     */
    private boolean isWxRealnameInProgress(String applymentStat) {
        if (StrUtil.isBlank(applymentStat)) return false;
        return "TRIGGERING".equals(applymentStat)
            || "APPLYMENT_STATE_WAITTING_FOR_AUDIT".equals(applymentStat)
            || "APPLYMENT_STATE_WAITTING_FOR_CONFIRM_CONTACT".equals(applymentStat)
            || "APPLYMENT_STATE_WAITTING_FOR_CONFIRM_LEGALPERSON".equals(applymentStat)
            || "APPLYMENT_STATE_PASSED".equals(applymentStat)
            || "APPLYMENT_STATE_EDITTING".equals(applymentStat);
    }

    /**
     * 调用实名认证提交接口前的防重判断。
     * 一旦状态已进入审核/扫码/通过/冻结阶段，说明已有有效流程在推进，不应再重复提交新的申请。
     */
    private boolean shouldSkipDuplicateWxRealnameSubmit(String applymentStat) {
        if (StrUtil.isBlank(applymentStat)) {
            return false;
        }
        return "APPLYMENT_STATE_WAITTING_FOR_AUDIT".equals(applymentStat)
                || "APPLYMENT_STATE_WAITTING_FOR_CONFIRM_CONTACT".equals(applymentStat)
                || "APPLYMENT_STATE_WAITTING_FOR_CONFIRM_LEGALPERSON".equals(applymentStat)
                || "APPLYMENT_STATE_PASSED".equals(applymentStat)
                || "APPLYMENT_STATE_FREEZED".equals(applymentStat);
    }

    /**
     * 查询同步时，忽略“更早阶段覆盖更晚阶段”的回退更新。
     * 失败态（驳回/作废）仍然允许覆盖，避免屏蔽真实失败。
     */
    private boolean shouldIgnoreWxApplymentStatRegression(String currentStat, String incomingStat) {
        if (StrUtil.isBlank(currentStat) || StrUtil.isBlank(incomingStat) || StrUtil.equals(currentStat, incomingStat)) {
            return false;
        }
        int currentRank = getWxApplymentProgressRank(currentStat);
        int incomingRank = getWxApplymentProgressRank(incomingStat);
        return currentRank >= 0 && incomingRank >= 0 && incomingRank < currentRank;
    }

    private int getWxApplymentProgressRank(String applymentStat) {
        if (StrUtil.isBlank(applymentStat)) {
            return -1;
        }
        switch (applymentStat) {
            case "TRIGGERING":
                return 0;
            case "APPLYMENT_STATE_NOAPPLY":
                return 1;
            case "APPLYMENT_STATE_EDITTING":
                return 2;
            case "APPLYMENT_STATE_WAITTING_FOR_AUDIT":
                return 3;
            case "APPLYMENT_STATE_WAITTING_FOR_CONFIRM_CONTACT":
                return 4;
            case "APPLYMENT_STATE_WAITTING_FOR_CONFIRM_LEGALPERSON":
                return 5;
            case "APPLYMENT_STATE_PASSED":
                return 6;
            case "APPLYMENT_STATE_FREEZED":
                return 7;
            default:
                return -1;
        }
    }
}