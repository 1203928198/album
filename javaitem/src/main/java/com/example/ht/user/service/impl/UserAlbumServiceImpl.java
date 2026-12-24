package com.example.ht.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.user.entity.UserAlbum;
import com.example.ht.user.mapper.UserAlbumMapper;
import com.example.ht.user.service.UserAlbumService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户相册服务实现类
 *
 * @author ht
 * @since 2024-12-02
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserAlbumServiceImpl implements UserAlbumService {

    private final UserAlbumMapper userAlbumMapper;

    @Override
    public List<UserAlbum> getUserAlbumPhotos(Long userId, Integer limit) {
        log.debug("获取用户相册照片，userId: {}, limit: {}", userId, limit);

        if (userId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }

        if (limit == null || limit <= 0) {
            limit = 9;
        }

        List<UserAlbum> albums = userAlbumMapper.selectByUserId(userId, limit);
        log.debug("查询到 {} 张相册照片", albums.size());

        return albums;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long uploadPhoto(Long userId, String photoUrl, Integer photoType, Integer sortOrder) {
        log.info("上传用户相册照片，userId: {}, photoUrl: {}", userId, photoUrl);

        if (userId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }

        if (photoUrl == null || photoUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("照片URL不能为空");
        }

        UserAlbum album = new UserAlbum();
        album.setUserId(userId);
        album.setPhotoUrl(photoUrl);
        album.setPhotoType(photoType != null ? photoType : 1);
        album.setSortOrder(sortOrder != null ? sortOrder : 0);
        album.setCreateTime(LocalDateTime.now());
        album.setUpdateTime(LocalDateTime.now());

        userAlbumMapper.insert(album);

        log.info("用户相册照片上传成功，userId: {}, photoId: {}", userId, album.getId());
        return album.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deletePhoto(Long userId, Long photoId) {
        log.info("删除用户相册照片，userId: {}, photoId: {}", userId, photoId);

        if (userId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }

        if (photoId == null) {
            throw new IllegalArgumentException("照片ID不能为空");
        }

        // 验证照片归属
        UserAlbum album = userAlbumMapper.selectById(photoId);
        if (album == null) {
            log.warn("照片不存在，photoId: {}", photoId);
            return false;
        }

        if (!album.getUserId().equals(userId)) {
            log.warn("照片不属于该用户，photoId: {}, userId: {}, photoUserId: {}",
                     photoId, userId, album.getUserId());
            throw new IllegalArgumentException("无权删除该照片");
        }

        // 逻辑删除
        int deleted = userAlbumMapper.deleteById(photoId);
        boolean success = deleted > 0;

        log.info("用户相册照片删除，userId: {}, photoId: {}, result: {}", userId, photoId, success);
        return success;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updatePhotoSort(Long userId, Long photoId, Integer newSortOrder) {
        log.info("更新用户相册照片排序，userId: {}, photoId: {}, newSort: {}",
                 userId, photoId, newSortOrder);

        if (userId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }

        if (photoId == null) {
            throw new IllegalArgumentException("照片ID不能为空");
        }

        if (newSortOrder == null) {
            throw new IllegalArgumentException("排序值不能为空");
        }

        // 验证照片归属
        UserAlbum album = userAlbumMapper.selectById(photoId);
        if (album == null || !album.getUserId().equals(userId)) {
            log.warn("照片不存在或不属于该用户，photoId: {}, userId: {}", photoId, userId);
            return false;
        }

        album.setSortOrder(newSortOrder);
        album.setUpdateTime(LocalDateTime.now());

        int updated = userAlbumMapper.updateById(album);
        boolean success = updated > 0;

        log.info("用户相册照片排序更新，userId: {}, photoId: {}, newSort: {}, result: {}",
                 userId, photoId, newSortOrder, success);
        return success;
    }
}
