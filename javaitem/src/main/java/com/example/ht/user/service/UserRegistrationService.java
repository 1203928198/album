package com.example.ht.user.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.example.ht.exception.BusinessException;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;

/** Serialize automatic registrations by verified identity, never by nickname. */
@Service
@RequiredArgsConstructor
public class UserRegistrationService {
    private final UserMapper mapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public User createOrFind(User proposed) {
        SortedSet<String> keys = new TreeSet<>();
        if (StringUtils.hasText(proposed.getPhone())) keys.add(DigestUtil.sha256Hex("phone:" + proposed.getPhone()));
        if (StringUtils.hasText(proposed.getOpenid())) keys.add(DigestUtil.sha256Hex("openid:" + proposed.getOpenid()));
        if (StringUtils.hasText(proposed.getUnionid())) keys.add(DigestUtil.sha256Hex("unionid:" + proposed.getUnionid()));
        if (keys.isEmpty()) throw new BusinessException(400, "缺少已验证的注册身份");
        for (String key : keys) {
            mapper.ensureRegistrationLock(key);
            mapper.lockRegistrationIdentity(key);
        }
        User existing = findIdentity(proposed);
        if (existing != null) return existing;
        String base = StringUtils.hasText(proposed.getUsername()) ? proposed.getUsername() : "user";
        base = base.substring(0, Math.min(base.length(), 20));
        for (int attempt = 0; attempt < 8; attempt++) {
            proposed.setId(null);
            proposed.setUsername(attempt == 0 ? base : base.substring(0, Math.min(base.length(), 7))
                    + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
            try {
                mapper.insert(proposed);
                return proposed;
            } catch (DuplicateKeyException conflict) {
                existing = findIdentity(proposed);
                if (existing != null) return existing;
            }
        }
        throw new BusinessException(409, "暂时无法创建账号，请稍后重试或联系客服");
    }

    private User findIdentity(User user) {
        User found = null;
        if (StringUtils.hasText(user.getPhone())) found = merge(found, mapper.selectByPhone(user.getPhone()));
        if (StringUtils.hasText(user.getUnionid())) found = merge(found, mapper.selectByUnionid(user.getUnionid()));
        if (StringUtils.hasText(user.getOpenid())) found = merge(found, mapper.selectByOpenid(user.getOpenid()));
        if (found != null && !Integer.valueOf(1).equals(found.getStatus()))
            throw new BusinessException(403, "该账号已停用，请联系客服");
        return found;
    }

    private User merge(User found, User next) {
        if (found != null && next != null && !Objects.equals(found.getId(), next.getId()))
            throw new BusinessException(409, "注册身份已关联不同账号，请先完成账号绑定");
        return found != null ? found : next;
    }
}
