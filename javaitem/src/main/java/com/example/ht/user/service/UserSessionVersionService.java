package com.example.ht.user.service;

import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserSessionVersionService {
    private final UserMapper mapper;

    public long currentVersion(String userId) {
        Long version = mapper.selectAuthVersion(Long.valueOf(userId));
        if (version == null) throw new IllegalArgumentException("用户不存在或已停用");
        return version;
    }
}
