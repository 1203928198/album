package com.example.ht.user.cache;

import com.example.ht.user.entity.User;
import lombok.Data;

import java.io.Serializable;

/**
 * Redis 缓存用轻量用户信息（仅产品列表展示所需字段，避免缓存 password/openid 等敏感字段）
 *
 * @author ht
 */
@Data
public class UserInfoCacheValue implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String nickname;

    private String phone;

    private String avatarName;

    private String avatarUrl;

    private Long avatarDocId;

    private Integer isVip;

    private Integer isAgent;

    private Long packageId;

    public static UserInfoCacheValue from(User user) {
        if (user == null) {
            return null;
        }
        UserInfoCacheValue v = new UserInfoCacheValue();
        v.setId(user.getId());
        v.setNickname(user.getNickname());
        v.setPhone(user.getPhone());
        v.setAvatarName(user.getAvatarName());
        v.setAvatarUrl(user.getAvatarUrl());
        v.setAvatarDocId(user.getAvatarDocId());
        v.setIsVip(user.getIsVip());
        v.setIsAgent(user.getIsAgent());
        v.setPackageId(user.getPackageId());
        return v;
    }

    public User toUser() {
        User user = new User();
        user.setId(id);
        user.setNickname(nickname);
        user.setPhone(phone);
        user.setAvatarName(avatarName);
        user.setAvatarUrl(avatarUrl);
        user.setAvatarDocId(avatarDocId);
        user.setIsVip(isVip);
        user.setIsAgent(isAgent);
        user.setPackageId(packageId);
        return user;
    }
}
