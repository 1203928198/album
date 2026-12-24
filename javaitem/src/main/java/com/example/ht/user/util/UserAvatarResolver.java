package com.example.ht.user.util;

import cn.hutool.core.util.StrUtil;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 卖家/用户头像：文档URL &gt; avatarUrl &gt; avatarName
 */
@Component
@RequiredArgsConstructor
public class UserAvatarResolver {

    private final SysDocService sysDocService;

    public Map<Long, String> resolveDocUrls(Collection<User> users) {
        if (users == null || users.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<Long> docIds = users.stream()
                .filter(Objects::nonNull)
                .map(User::getAvatarDocId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (docIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, String> urls = sysDocService.resolveAccessUrlByIds(docIds);
        return urls == null ? Collections.emptyMap() : urls;
    }

    public Map<Long, String> resolveByUserId(Collection<User> users) {
        Map<Long, String> docUrls = resolveDocUrls(users);
        Map<Long, String> result = new HashMap<>();
        if (users == null) {
            return result;
        }
        for (User user : users) {
            if (user == null || user.getId() == null) {
                continue;
            }
            String url = resolve(user, docUrls);
            if (StrUtil.isNotBlank(url)) {
                result.put(user.getId(), url);
            }
        }
        return result;
    }

    public String resolve(User user, Map<Long, String> docUrlMap) {
        if (user == null) {
            return null;
        }
        return pick(user.getAvatarUrl(), user.getAvatarName(), user.getAvatarDocId(), docUrlMap);
    }

    public String pick(String avatarUrl, String avatarName, Long avatarDocId, Map<Long, String> docUrlMap) {
        if (avatarDocId != null && docUrlMap != null) {
            String docUrl = docUrlMap.get(avatarDocId);
            if (StrUtil.isNotBlank(docUrl)) {
                return docUrl;
            }
        }
        if (StrUtil.isNotBlank(avatarUrl)) {
            return avatarUrl;
        }
        if (StrUtil.isNotBlank(avatarName)) {
            return avatarName;
        }
        return null;
    }

    public Map<Long, String> resolveDocUrlsByIds(Collection<Long> avatarDocIds) {
        if (avatarDocIds == null || avatarDocIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<Long> ids = avatarDocIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, String> urls = sysDocService.resolveAccessUrlByIds(ids);
        return urls == null ? Collections.emptyMap() : urls;
    }
}
