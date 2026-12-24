package com.example.ht.user.service.impl;

import com.example.ht.exception.BusinessException;
import com.example.ht.common.ErrorCode;
import com.example.ht.config.JiguangVerificationProperties;
import com.example.ht.user.dto.JiguangLoginDTO;
import com.example.ht.user.dto.JiguangLoginResponseDTO;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.JiguangVerificationService;
import com.example.ht.util.JwtUtil;
import com.example.ht.util.DiceBearUtil;
import com.example.ht.doc.service.SysDocService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;

/**
 * 极光认证服务实现类
 *
 * @author System
 * @date 2025-01-26
 */
@Slf4j
@Service
@ConditionalOnProperty(prefix = "jiguang.verification", name = "enabled", havingValue = "true")
public class JiguangVerificationServiceImpl implements JiguangVerificationService {
    @javax.annotation.Resource
    private com.example.ht.service.WithdrawalInstructionsService withdrawalInstructionsService;


    @Resource
    private JiguangVerificationProperties properties;

    @Resource
    private UserMapper userMapper;

    @Resource
    private JwtUtil jwtUtil;

    @Resource
    private SysDocService sysDocService;

    @Resource
    private DiceBearUtil diceBearUtil;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Transactional(rollbackFor = Exception.class)
    public JiguangLoginResponseDTO jiguangLogin(JiguangLoginDTO loginDTO) {
        log.info("极光一键登录开始，loginToken: {}", maskToken(loginDTO.getLoginToken()));

        try {
            // 1. 验证loginToken并获取手机号
            String phone = verifyLoginToken(loginDTO.getLoginToken());
            log.info("极光认证成功，获取到手机号: {}", maskPhone(phone));

            // 2. 查询或创建用户
            User user = userMapper.selectByPhone(phone);
            boolean isNewUser = false;

            if (user == null) {
                // 新用户，创建账号
                isNewUser = true;
                user = createNewUser(phone, loginDTO);
                log.info("创建新用户成功，userId: {}", user.getUserId());
            } else {
                // 老用户，更新登录信息
                updateUserLoginInfo(user, loginDTO);
                log.info("用户登录成功，userId: {}", user.getUserId());
            }

            // 3. 生成JWT token
            String token = jwtUtil.generateToken(phone, String.valueOf(user.getUserId()));
            withdrawalInstructionsService.clearLoginShown(user.getUserId());

            // 4. 构建响应
            String avatarUrl = user.getAvatarUrl();
            if (user.getAvatarDocId() != null) {
                String url = sysDocService.resolveAccessUrl(sysDocService.getById(user.getAvatarDocId()));
                if (StringUtils.hasText(url)) {
                    avatarUrl = url;
                }
            }
            return JiguangLoginResponseDTO.builder()
                    .token(token)
                    .user(JiguangLoginResponseDTO.UserInfoDTO.builder()
                            .userId(user.getUserId())
                            .phone(user.getPhone())
                            .nickname(user.getNickname())
                            .avatarUrl(avatarUrl)
                            .avatarName(user.getAvatarName())
                            .build())
                    .isNewUser(isNewUser)
                    .build();

        } catch (BusinessException e) {
            log.error("极光一键登录失败: {}", e.getMessage());
            throw e;
        } catch (Exception e) {
            log.error("极光一键登录异常", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "登录失败，请重试");
        }
    }

    @Override
    public String verifyLoginToken(String loginToken) {
        if (!StringUtils.hasText(loginToken)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "loginToken不能为空");
        }

        try {
            // 构建极光认证API请求
            String apiUrl = properties.getApiUrl() + "/v1/web/loginTokenVerify";
            URL url = new URL(apiUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();

            // 设置请求方法和请求头
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Authorization", getBasicAuth());
            conn.setDoOutput(true);
            conn.setConnectTimeout(properties.getConnectTimeout());
            conn.setReadTimeout(properties.getReadTimeout());

            // 构建请求体
            String requestBody = String.format("{\"loginToken\":\"%s\"}", loginToken);

            // 发送请求
            try (OutputStream os = conn.getOutputStream()) {
                byte[] input = requestBody.getBytes(StandardCharsets.UTF_8);
                os.write(input, 0, input.length);
            }

            // 读取响应
            int responseCode = conn.getResponseCode();
            StringBuilder response = new StringBuilder();

            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(
                            responseCode >= 200 && responseCode < 300
                                    ? conn.getInputStream()
                                    : conn.getErrorStream(),
                            StandardCharsets.UTF_8))) {
                String responseLine;
                while ((responseLine = br.readLine()) != null) {
                    response.append(responseLine.trim());
                }
            }

            log.info("极光认证API响应码: {}, 响应体: {}", responseCode, response.toString());

            // 解析响应
            JsonNode jsonNode = objectMapper.readTree(response.toString());

            if (responseCode == 200 && jsonNode.has("phone")) {
                return jsonNode.get("phone").asText();
            } else {
                String errorMsg = jsonNode.has("message")
                        ? jsonNode.get("message").asText()
                        : "验证失败";
                log.error("极光认证失败: {}", errorMsg);
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "一键登录验证失败：" + errorMsg);
            }

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("调用极光认证API异常", e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "一键登录服务异常，请使用其他方式登录");
        }
    }

    @Override
    public boolean isServiceAvailable() {
        return properties.isEnabled()
                && StringUtils.hasText(properties.getAppKey())
                && StringUtils.hasText(properties.getMasterSecret());
    }

    /**
     * 创建新用户
     */
    private User createNewUser(String phone, JiguangLoginDTO loginDTO) {
        User user = new User();
        user.setPhone(phone);
        user.setNickname("用户_" + phone.substring(phone.length() - 4)); // 默认昵称
        user.setAvatarUrl(diceBearUtil.userAvatar(phone));
        user.setStatus(1); // 正常状态
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());

        // 设置设备信息（如果有）
        if (StringUtils.hasText(loginDTO.getDevice())) {
            user.setDevice(loginDTO.getDevice());
        }
        if (StringUtils.hasText(loginDTO.getDeviceInfo())) {
            user.setDeviceInfo(loginDTO.getDeviceInfo());
        }
        if (StringUtils.hasText(loginDTO.getIpAddress())) {
            user.setIpAddress(loginDTO.getIpAddress());
        }

        userMapper.insert(user);
        return user;
    }

    /**
     * 更新用户登录信息
     */
    private void updateUserLoginInfo(User user, JiguangLoginDTO loginDTO) {
        boolean needUpdate = false;

        if (StringUtils.hasText(loginDTO.getDevice()) && !loginDTO.getDevice().equals(user.getDevice())) {
            user.setDevice(loginDTO.getDevice());
            needUpdate = true;
        }
        if (StringUtils.hasText(loginDTO.getDeviceInfo()) && !loginDTO.getDeviceInfo().equals(user.getDeviceInfo())) {
            user.setDeviceInfo(loginDTO.getDeviceInfo());
            needUpdate = true;
        }
        if (StringUtils.hasText(loginDTO.getIpAddress()) && !loginDTO.getIpAddress().equals(user.getIpAddress())) {
            user.setIpAddress(loginDTO.getIpAddress());
            needUpdate = true;
        }

        if (needUpdate) {
            user.setUpdateTime(LocalDateTime.now());
            userMapper.updateById(user);
        }
    }

    /**
     * 获取Basic认证头
     */
    private String getBasicAuth() {
        String auth = properties.getAppKey() + ":" + properties.getMasterSecret();
        String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes(StandardCharsets.UTF_8));
        return "Basic " + encodedAuth;
    }

    /**
     * 脱敏手机号
     */
    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 11) {
            return "****";
        }
        return phone.substring(0, 3) + "****" + phone.substring(7);
    }

    /**
     * 脱敏token
     */
    private String maskToken(String token) {
        if (token == null || token.length() <= 20) {
            return "****";
        }
        return token.substring(0, 10) + "****" + token.substring(token.length() - 10);
    }
}
