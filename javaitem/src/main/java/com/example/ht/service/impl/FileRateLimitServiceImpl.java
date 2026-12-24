package com.example.ht.service.impl;

import com.example.ht.newdata.entity.AdminPackage;
import com.example.ht.newdata.mapper.AdminPackageMapper;
import com.example.ht.user.entity.User;
import com.example.ht.service.FileRateLimitService;
import com.example.ht.user.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.PostConstruct;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 文件上传限流与鉴权服务实现类
 * 
 * @author ht
 * @since 2024-01-01
 */
@Slf4j
@Service
public class FileRateLimitServiceImpl implements FileRateLimitService {

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired
    private UserService userService;

    @Autowired
    private AdminPackageMapper adminPackageMapper;

    // 限流配置
    @Value("${file.rate-limit.max-files-per-minute:10}")
    private int maxFilesPerMinute;

    @Value("${file.rate-limit.max-size-per-minute:52428800}") // 1000MB
    private long maxSizePerMinute;

    @Value("${file.rate-limit.max-files-per-hour:100}")
    private int maxFilesPerHour;

    @Value("${file.rate-limit.max-size-per-hour:524288000}") // 5000MB
    private long maxSizePerHour;

    // 配额配置
    @Value("${file.quota.default-user-limit:1073741824}") // 1GB
    private long defaultUserQuotaLimit;

    @Value("${file.quota.vip-user-limit:5368709120}") // 5GB
    private long vipUserQuotaLimit;

    @Value("${file.quota.admin-user-limit:10737418240}") // 10GB
    private long adminUserQuotaLimit;

    // 权限配置
    @Value("${file.permission.max-file-size-normal:10485760}") // 10MB
    private long maxFileSizeNormal;

    @Value("${file.permission.max-file-size-vip:52428800}") // 50MB
    private long maxFileSizeVip;

    @Value("${file.permission.max-file-size-admin:104857600}") // 100MB
    private long maxFileSizeAdmin;

    // Redis键前缀
    private static final String RATE_LIMIT_KEY_PREFIX = "file_rate_limit:";
    private static final String QUOTA_KEY_PREFIX = "file_quota:";
    private static final String UPLOAD_RECORD_PREFIX = "file_upload_record:";

    // 限制路径配置
    private Set<String> restrictedPaths;
    private Set<String> adminOnlyPaths;

    @PostConstruct
    public void init() {
        // 初始化限制路径配置
        restrictedPaths = new java.util.HashSet<>(java.util.Arrays.asList("/system", "/config", "/admin", "/private"));
        adminOnlyPaths = new java.util.HashSet<>(java.util.Arrays.asList("/system", "/config", "/admin"));
    }

    @Override
    public boolean checkUploadPermission(Long userId, String path) {
        try {
            // 1. 检查用户是否存在
            if (userId == null) {
                log.warn("用户ID为空，拒绝上传");
                return false;
            }

            // 2. 检查路径权限
            if (!checkPathPermission(userId, path)) {
                log.warn("用户{}没有路径{}的上传权限", userId, path);
                return false;
            }

            return true;

        } catch (Exception e) {
            log.error("检查上传权限时发生异常", e);
            return false;
        }
    }

    @Override
    public boolean checkRateLimit(Long userId, long fileSize) {
        try {
            String minuteKey = RATE_LIMIT_KEY_PREFIX + "minute:" + userId;
            String hourKey = RATE_LIMIT_KEY_PREFIX + "hour:" + userId;

            // 检查每分钟限制
            if (!checkRateLimitByKey(minuteKey, 1, maxFilesPerMinute, fileSize, maxSizePerMinute, 60)) {
                log.warn("用户{}超过每分钟上传限制", userId);
                return false;
            }

            // 检查每小时限制
            if (!checkRateLimitByKey(hourKey, 1, maxFilesPerHour, fileSize, maxSizePerHour, 3600)) {
                log.warn("用户{}超过每小时上传限制", userId);
                return false;
            }

            return true;

        } catch (Exception e) {
            log.error("检查限流时发生异常", e);
            return false;
        }
    }

    @Override
    public boolean checkQuotaLimit(Long userId, long fileSize) {
        try {
            long usedQuota = getUserUsedQuota(userId);
            long quotaLimit = getUserQuotaLimit(userId);

            if (usedQuota + fileSize > quotaLimit) {
                log.warn("用户{}配额不足，已用：{}，限制：{}，文件大小：{}", 
                    userId, usedQuota, quotaLimit, fileSize);
                return false;
            }

            return true;

        } catch (Exception e) {
            log.error("检查配额限制时发生异常", e);
            return false;
        }
    }

    @Override
    public boolean checkRolePermission(User user, String path) {
        try {
            if (user == null) return false;

            // 管理员有所有权限
            if (isAdmin(user)) {
                return true;
            }

            // 检查管理员专用路径
            if (isAdminOnlyPath(path)) {
                return false;
            }

            // 普通用户和VIP用户可以访问非限制路径
            return !isRestrictedPath(path);

        } catch (Exception e) {
            log.error("检查角色权限时发生异常", e);
            return false;
        }
    }

    @Override
    public boolean checkFileSizePermission(User user, long fileSize) {
        try {
            if (user == null) return false;

            if (isAdmin(user)) {
                return fileSize <= maxFileSizeAdmin;
            } else if (isVipUser(user)) {
                return fileSize <= maxFileSizeVip;
            } else {
                return fileSize <= maxFileSizeNormal;
            }

        } catch (Exception e) {
            log.error("检查文件大小权限时发生异常", e);
            return false;
        }
    }

    @Override
    public boolean checkPathPermission(Long userId, String path) {
        try {
            User user = userService.getById(userId);
            return checkRolePermission(user, path);

        } catch (Exception e) {
            log.error("检查路径权限时发生异常", e);
            return false;
        }
    }

    @Override
    public void recordUpload(Long userId, MultipartFile file, String path) {
        try {
            String recordKey = UPLOAD_RECORD_PREFIX + userId + ":" +
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmm"));

            // 记录上传信息
            redisTemplate.opsForHash().put(recordKey, "fileName", file.getOriginalFilename());
            redisTemplate.opsForHash().put(recordKey, "fileSize", file.getSize());
            redisTemplate.opsForHash().put(recordKey, "path", path);
            redisTemplate.opsForHash().put(recordKey, "timestamp", System.currentTimeMillis());

            // 设置过期时间（24小时）
            redisTemplate.expire(recordKey, 24, TimeUnit.HOURS);

            // 更新用户配额使用量
            updateUserQuotaUsage(userId, file.getSize());

        } catch (Exception e) {
            log.error("记录上传操作时发生异常", e);
        }
    }

    @Override
    public void recordUpload(Long userId, Long fileSize, String path) {
        try {
            String recordKey = UPLOAD_RECORD_PREFIX + userId + ":" +
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmm"));

            redisTemplate.opsForHash().put(recordKey, "fileName", "url-upload");
            redisTemplate.opsForHash().put(recordKey, "fileSize", fileSize);
            redisTemplate.opsForHash().put(recordKey, "path", path);
            redisTemplate.opsForHash().put(recordKey, "timestamp", System.currentTimeMillis());

            redisTemplate.expire(recordKey, 24, TimeUnit.HOURS);

            updateUserQuotaUsage(userId, fileSize);

        } catch (Exception e) {
            log.error("记录上传操作时发生异常", e);
        }
    }

    @Override
    public long getUserUsedQuota(Long userId) {
        try {
            String quotaKey = QUOTA_KEY_PREFIX + userId;
            Object usedQuota = redisTemplate.opsForValue().get(quotaKey);
            return usedQuota != null ? Long.parseLong(usedQuota.toString()) : 0L;

        } catch (Exception e) {
            log.error("获取用户配额使用量时发生异常", e);
            return 0L;
        }
    }

    @Override
    public long getUserQuotaLimit(Long userId) {
        try {
            User user = userService.getById(userId);
            if (user == null) return defaultUserQuotaLimit;

            if (isAdmin(user)) {
                return adminUserQuotaLimit;
            } else if (isVipUser(user)) {
                return getVipQuotaLimit(user);
            } else {
                return defaultUserQuotaLimit;
            }

        } catch (Exception e) {
            log.error("获取用户配额限制时发生异常", e);
            return defaultUserQuotaLimit;
        }
    }

    @Override
    public void cleanupExpiredRecords() {
        try {
            // 清理过期的限流记录和上传记录
            // 这里可以实现定时任务清理逻辑
            log.info("清理过期的文件上传记录");

        } catch (Exception e) {
            log.error("清理过期记录时发生异常", e);
        }
    }

    /**
     * 检查指定键的限流状态
     */
    private boolean checkRateLimitByKey(String key, int increment, int maxCount,
                                        long sizeIncrement, long maxSize, int expireSeconds) {
        try {
            String countKey = key + ":count";
            String sizeKey = key + ":size";

            // 1. 先获取当前次数（不自增）
            Long currCount = 0L;
            Object countObj = redisTemplate.opsForValue().get(countKey);
            if (countObj != null) {
                if (countObj instanceof Integer) {
                    currCount = ((Integer) countObj).longValue();
                } else if (countObj instanceof Long) {
                    currCount = (Long) countObj;
                }
            }

            // 超过限制直接拒绝
            if (currCount >= maxCount) {
                return false;
            }

            // 2. 没超过再自增，并且每次都刷新过期时间
            redisTemplate.opsForValue().increment(countKey, increment);
            redisTemplate.expire(countKey, expireSeconds, TimeUnit.SECONDS);

            // 3. 先获取当前大小（不自增）
            Long currSize = 0L;
            Object sizeObj = redisTemplate.opsForValue().get(sizeKey);
            if (sizeObj != null) {
                if (sizeObj instanceof Integer) {
                    currSize = ((Integer) sizeObj).longValue();
                } else if (sizeObj instanceof Long) {
                    currSize = (Long) sizeObj;
                }
            }

            // 大小超限
            if (currSize >= maxSize) {
                return false;
            }

            // 4. 自增并刷新过期
            redisTemplate.opsForValue().increment(sizeKey, sizeIncrement);
            redisTemplate.expire(sizeKey, expireSeconds, TimeUnit.SECONDS);

            return true;

        } catch (Exception e) {
            log.error("检查限流状态时发生异常", e);
            return false;
        }
    }

    /**
     * 更新用户配额使用量
     */
    private void updateUserQuotaUsage(Long userId, long fileSize) {
        try {
            String quotaKey = QUOTA_KEY_PREFIX + userId;
            redisTemplate.opsForValue().increment(quotaKey, fileSize);
            // 设置配额记录的过期时间（30天）
            redisTemplate.expire(quotaKey, 30, TimeUnit.DAYS);

        } catch (Exception e) {
            log.error("更新用户配额使用量时发生异常", e);
        }
    }

    /**
     * 判断是否为管理员
     */
    private boolean isAdmin(User user) {
        // 与现有管理员校验保持一致：用户名为admin视为管理员
        return user != null && "admin".equals(user.getUsername());
    }

    /**
     * 判断是否为VIP用户
     */
    private boolean isVipUser(User user) {
        return user != null && user.getIsVip() != null && user.getIsVip() == 1;
    }

    /**
     * 获取VIP用户配额：优先使用当前套餐配置，缺失时回退到默认VIP配额。
     */
    private long getVipQuotaLimit(User user) {
        if (user == null || user.getPackageId() == null) {
            return vipUserQuotaLimit;
        }

        try {
            AdminPackage adminPackage = adminPackageMapper.selectById(user.getPackageId());
            if (adminPackage == null) {
                return vipUserQuotaLimit;
            }

            Long storageBytes = adminPackage.getStorageBytes();
            if (storageBytes != null) {
                return storageBytes <= 0 ? Long.MAX_VALUE : storageBytes;
            }

            Long parsedStorageBytes = parseStorageBytes(adminPackage.getStorageSize(), adminPackage.getUnit());
            return parsedStorageBytes != null ? parsedStorageBytes : vipUserQuotaLimit;
        } catch (Exception e) {
            log.warn("读取VIP套餐配额失败，使用默认VIP配额: userId={}, packageId={}",
                    user.getId(), user.getPackageId(), e);
            return vipUserQuotaLimit;
        }
    }

    private Long parseStorageBytes(String storageSize, String unit) {
        if (!StringUtils.hasText(storageSize)) {
            return null;
        }

        String sizeText = storageSize.trim();
        String unitText = StringUtils.hasText(unit) ? unit.trim() : "";
        String combined = (sizeText + unitText).trim().toUpperCase();
        if (combined.contains("无限") || combined.contains("UNLIMITED")) {
            return Long.MAX_VALUE;
        }

        String numberText = combined.replaceAll("[^0-9.]", "");
        if (!StringUtils.hasText(numberText)) {
            return null;
        }

        BigDecimal size = new BigDecimal(numberText);
        long multiplier;
        if (combined.contains("TB") || combined.contains("T")) {
            multiplier = 1024L * 1024L * 1024L * 1024L;
        } else if (combined.contains("MB") || combined.contains("M")) {
            multiplier = 1024L * 1024L;
        } else if (combined.contains("KB") || combined.contains("K")) {
            multiplier = 1024L;
        } else {
            multiplier = 1024L * 1024L * 1024L;
        }
        return size.multiply(BigDecimal.valueOf(multiplier)).longValue();
    }

    /**
     * 判断路径是否为限制路径
     */
    private boolean isRestrictedPath(String path) {
        if (!StringUtils.hasText(path)) return false;
        
        return restrictedPaths.stream().anyMatch(restrictedPath -> 
            path.toLowerCase().startsWith(restrictedPath.toLowerCase()));
    }

    /**
     * 判断路径是否为管理员专用路径
     */
    private boolean isAdminOnlyPath(String path) {
        if (!StringUtils.hasText(path)) return false;
        
        return adminOnlyPaths.stream().anyMatch(adminPath -> 
            path.toLowerCase().startsWith(adminPath.toLowerCase()));
    }
}
