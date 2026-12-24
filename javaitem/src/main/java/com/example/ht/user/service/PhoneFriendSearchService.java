package com.example.ht.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.exception.BusinessException;
import com.example.ht.user.dto.FollowUserDTO;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PhoneFriendSearchService {
    private final UserMapper userMapper;
    private final UserFollowService followService;
    private final PhoneSearchPrivacyService privacyService;

    public List<FollowUserDTO> search(Long currentUserId, String phone) {
        if (currentUserId == null) throw new BusinessException(401, "未登录");
        String normalized = phone == null ? "" : phone.trim();
        if (!normalized.matches("^1[3-9]\\d{9}$")) {
            throw new BusinessException(400, "请输入完整的11位手机号");
        }
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getPhone, normalized).eq(User::getStatus, 1).last("LIMIT 1"));
        if (user == null || currentUserId.equals(user.getId())) return Collections.emptyList();
        if (!privacyService.isAllowed(user.getId())) return Collections.emptyList();
        FollowUserDTO dto = new FollowUserDTO();
        dto.setId(user.getId());
        dto.setNickname(user.getNickname());
        dto.setAvatarUrl(user.getAvatarUrl());
        dto.setAvatarName(user.getAvatarName());
        dto.setIsFollowing(followService.isFollowing(currentUserId, user.getId()));
        // Do not return phone, password, OpenID or other private user fields.
        return Collections.singletonList(dto);
    }
}
