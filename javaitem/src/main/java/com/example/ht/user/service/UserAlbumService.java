package com.example.ht.user.service;

import com.example.ht.user.entity.UserAlbum;

import java.util.List;

/**
 * 用户相册服务接口
 *
 * @author ht
 * @since 2024-12-02
 */
public interface UserAlbumService {

    /**
     * 获取用户相册照片（最多指定数量）
     *
     * @param userId 用户ID
     * @param limit 限制数量（默认9张）
     * @return 相册照片列表
     */
    List<UserAlbum> getUserAlbumPhotos(Long userId, Integer limit);

    /**
     * 上传相册照片
     *
     * @param userId 用户ID
     * @param photoUrl 照片URL
     * @param photoType 照片类型：1=普通照片，2=封面照片
     * @param sortOrder 排序顺序
     * @return 照片ID
     */
    Long uploadPhoto(Long userId, String photoUrl, Integer photoType, Integer sortOrder);

    /**
     * 删除相册照片
     *
     * @param userId 用户ID
     * @param photoId 照片ID
     * @return 是否删除成功
     */
    boolean deletePhoto(Long userId, Long photoId);

    /**
     * 更新照片排序
     *
     * @param userId 用户ID
     * @param photoId 照片ID
     * @param newSortOrder 新的排序顺序
     * @return 是否更新成功
     */
    boolean updatePhotoSort(Long userId, Long photoId, Integer newSortOrder);
}
