package com.example.ht.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.user.entity.UserAlbum;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 用户相册Mapper接口
 *
 * @author ht
 * @since 2024-12-02
 */
@Mapper
public interface UserAlbumMapper extends BaseMapper<UserAlbum> {

    /**
     * 查询用户相册照片（按sort_order排序，最多指定数量）
     *
     * @param userId 用户ID
     * @param limit 限制数量
     * @return 相册照片列表
     */
    List<UserAlbum> selectByUserId(@Param("userId") Long userId, @Param("limit") Integer limit);
}
