package com.example.ht.feed.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.ht.feed.dto.DynamicQueryDTO;
import com.example.ht.feed.dto.UserDynamicDTO;
import com.example.ht.feed.entity.UserDynamic;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 用户动态 Mapper 接口
 * 
 * @author ht
 * @since 2025-08-29
 */
@Mapper
public interface UserDynamicMapper extends BaseMapper<UserDynamic> {

    /** 原子增加点赞数，避免高并发点赞时“读-改-写”覆盖其他请求的结果。 */
    @Update("UPDATE user_dynamic SET like_count = COALESCE(like_count, 0) + 1 WHERE id = #{dynamicId}")
    int incrementLikeCount(@Param("dynamicId") Long dynamicId);

    /** 原子减少点赞数，计数不低于 0。 */
    @Update("UPDATE user_dynamic SET like_count = GREATEST(COALESCE(like_count, 0) - 1, 0) WHERE id = #{dynamicId}")
    int decrementLikeCount(@Param("dynamicId") Long dynamicId);

    /**
     * 分页查询用户动态列表（含关联信息）
     * 
     * @param page 分页对象
     * @param query 查询条件
     * @return 动态列表
     */
    IPage<UserDynamicDTO> selectDynamicList(
            @Param("page") IPage<UserDynamicDTO> page,
            @Param("query") DynamicQueryDTO query
    );

    /**
     * 查询用户时间线动态
     * 
     * @param page 分页对象
     * @param userId 用户ID
     * @param timelineType 时间线类型
     * @param sortBy 排序方式
     * @param sortOrder 排序方向
     * @return 动态列表
     */
    IPage<UserDynamicDTO> selectTimelineDynamicList(
            @Param("page") IPage<UserDynamicDTO> page,
            @Param("userId") Long userId,
            @Param("timelineType") Integer timelineType,
            @Param("sortBy") String sortBy,
            @Param("sortOrder") String sortOrder
    );

    /**
     * 查询热门动态
     * 
     * @param page 分页对象
     * @param userId 当前用户ID（用于查询互动状态）
     * @return 热门动态列表
     */
    IPage<UserDynamicDTO> selectHotDynamicList(
            @Param("page") IPage<UserDynamicDTO> page,
            @Param("userId") Long userId
    );

    /**
     * 查询关注用户的动态
     * 
     * @param page 分页对象
     * @param userId 用户ID
     * @return 关注动态列表
     */
    IPage<UserDynamicDTO> selectFollowingDynamicList(
            @Param("page") IPage<UserDynamicDTO> page,
            @Param("userId") Long userId
    );

    /**
     * 查询用户个人动态
     * 
     * @param page 分页对象
     * @param userId 用户ID
     * @param viewerUserId 查看者用户ID（用于隐私判断）
     * @return 个人动态列表
     */
    IPage<UserDynamicDTO> selectUserDynamicList(
            @Param("page") IPage<UserDynamicDTO> page,
            @Param("userId") Long userId,
            @Param("viewerUserId") Long viewerUserId
    );

    /**
     * 查询动态详情（含关联信息）
     * 
     * @param dynamicId 动态ID
     * @param userId 当前用户ID（用于查询互动状态）
     * @return 动态详情
     */
    UserDynamicDTO selectDynamicDetail(
            @Param("dynamicId") Long dynamicId,
            @Param("userId") Long userId
    );

    /**
     * 统计用户今日发布的动态数量
     * 
     * @param userId 用户ID
     * @param dynamicType 动态类型
     * @return 今日动态数量
     */
    Integer countTodayDynamicByType(
            @Param("userId") Long userId,
            @Param("dynamicType") Integer dynamicType
    );

    /**
     * 统计用户累计发布的动态数量
     * 
     * @param userId 用户ID
     * @param dynamicType 动态类型
     * @return 累计动态数量
     */
    Integer countTotalDynamicByType(
            @Param("userId") Long userId,
            @Param("dynamicType") Integer dynamicType
    );

    /**
     * 查询需要推送到时间线的用户列表
     * 
     * @param publishUserId 发布动态的用户ID
     * @return 需要推送的用户ID列表
     */
    @Select("SELECT follower_id FROM user_follow " +
            "WHERE following_id = #{publishUserId} AND status = 1")
    List<Long> selectTimelinePushUsers(@Param("publishUserId") Long publishUserId);

    /**
     * 查询今日动态列表
     * 
     * @param page 分页对象
     * @param userId 用户ID
     * @return 今日动态列表
     */
    IPage<UserDynamicDTO> selectTodayDynamicList(
            @Param("page") IPage<UserDynamicDTO> page,
            @Param("userId") Long userId
    );

    /**
     * 统计用户全部商品数量
     * 
     * @param userId 用户ID
     * @return 商品数量
     */
    @Select("SELECT COUNT(*) FROM product_info WHERE user_id = #{userId} AND product_status = 1")
    Integer countTotalProductByUser(@Param("userId") Long userId);

    /**
     * 统计用户今日上架商品数量
     * 
     * @param userId 用户ID
     * @return 今日商品数量
     */
    @Select("SELECT COUNT(*) FROM product_info WHERE user_id = #{userId} AND product_status = 1 AND DATE(create_time) = CURDATE()")
    Integer countTodayProductByUser(@Param("userId") Long userId);
}
