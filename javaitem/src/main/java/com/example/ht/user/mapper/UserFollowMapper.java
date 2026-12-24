package com.example.ht.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.user.dto.FollowUserDTO;
import com.example.ht.user.dto.SimpleFollowerDTO;
import com.example.ht.user.entity.UserFollow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Mapper
public interface UserFollowMapper extends BaseMapper<UserFollow> {

    /**
     * 查询关注用户列表（带用户信息）
     */
    @Select("SELECT u.id, u.username, u.nickname,u.memo, u.avatar_name as avatarName, u.avatar_url as avatarUrl, u.avatar_doc_id as avatarDocId, " +
            "uf.remark, uf.follow_time as followTime, uf.is_mutual as isMutual " +
            "FROM user_follow uf " +
            "LEFT JOIN sys_user u ON uf.following_id = u.id " +
            "WHERE uf.follower_id = #{userId} AND uf.status = 1 AND u.nickname like CONCAT('%', #{searchWords}, '%')" +
            "ORDER BY uf.follow_time DESC " +
            "LIMIT #{limit} OFFSET #{offset}")
    List<FollowUserDTO> selectFollowingUsersWithInfo(@Param("userId") Long userId,
                                                     @Param("offset") int offset,
                                                     @Param("limit") int limit,
                                                     @Param("searchWords") String searchWords);

    /**
     * 查询粉丝用户列表（带用户信息）
     */
    @Select("SELECT u.id, u.username, u.nickname,u.memo, u.avatar_name as avatarName, u.avatar_url as avatarUrl, u.avatar_doc_id as avatarDocId, " +
            "uf.remark, uf.follow_time as followTime, uf.is_mutual as isMutual " +
            "FROM user_follow uf " +
            "LEFT JOIN sys_user u ON uf.follower_id = u.id " +
            "WHERE uf.following_id = #{userId} AND uf.status = 1 AND u.nickname like CONCAT('%', #{searchWords}, '%')" +
            "ORDER BY uf.follow_time DESC " +
            "LIMIT #{limit} OFFSET #{offset}")
    List<FollowUserDTO> selectFollowerUsersWithInfo(@Param("userId") Long userId,
                                                    @Param("offset") int offset,
                                                    @Param("limit") int limit,
                                                    @Param("searchWords") String searchWords);

    /**
     * 查询互相关注好友列表
     */
    @Select("SELECT u.id, u.username, u.nickname,u.memo, u.avatar_name as avatarName, u.avatar_url as avatarUrl, u.avatar_doc_id as avatarDocId, " +
            "uf.remark, uf.follow_time as followTime " +
            "FROM user_follow uf " +
            "LEFT JOIN sys_user u ON uf.following_id = u.id " +
            "WHERE uf.follower_id = #{userId} AND uf.status = 1 AND uf.is_mutual = 1 " +
            "ORDER BY uf.follow_time DESC")
    List<FollowUserDTO> selectMutualFriendsWithInfo(@Param("userId") Long userId);

    /**
     * 统计关注数量
     */
    @Select("SELECT COUNT(*) FROM user_follow " +
            "WHERE follower_id = #{userId} AND status = 1")
    Integer countFollowing(@Param("userId") Long userId);

    /**
     * 统计粉丝数量
     */
    @Select("SELECT COUNT(*) FROM user_follow " +
            "WHERE following_id = #{userId} AND status = 1")
    Integer countFollowers(@Param("userId") Long userId);

    /**
     * 批量统计关注数量（管理端「用户经营总览」列表按页补数用）。
     *
     * <p><b>为什么要批量</b>：列表每页 20 行，若调用 {@link #countFollowing(Long)} 就是 20 次查询。
     * 这里一次 {@code IN + GROUP BY} 取回当页所有用户的关注数。</p>
     *
     * <p>走已存在索引 {@code idx_user_follow_follower_status_following (follower_id, status, following_id)}
     * （V20260818 新增），无需新建索引。</p>
     *
     * @param ids 当页用户 id 集合（非空；调用方需保证不超过 SQL 参数上限）
     * @return 每行 {userId, cnt}；关注数为 0 的用户不会出现在结果里
     */
    @Select("<script>"
            + "SELECT follower_id AS userId, COUNT(*) AS cnt FROM user_follow "
            + "WHERE status = 1 AND follower_id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
            + "GROUP BY follower_id"
            + "</script>")
    List<Map<String, Object>> countFollowingByUserIds(@Param("ids") Collection<Long> ids);

    /**
     * 批量统计粉丝数量（ES {@code shop_stat_view} 未命中时的降级来源）。
     *
     * <p>走已存在索引 {@code idx_following_status (following_id, status)}
     * （V20260919 新增），无需新建索引。</p>
     *
     * @param ids 当页用户 id 集合
     * @return 每行 {userId, cnt}；粉丝数为 0 的用户不会出现在结果里
     */
    @Select("<script>"
            + "SELECT following_id AS userId, COUNT(*) AS cnt FROM user_follow "
            + "WHERE status = 1 AND following_id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
            + "GROUP BY following_id"
            + "</script>")
    List<Map<String, Object>> countFollowersByUserIds(@Param("ids") Collection<Long> ids);

    /**
     * 统计互相关注数量
     */
    @Select("SELECT COUNT(*) FROM user_follow " +
            "WHERE follower_id = #{userId} AND status = 1 AND is_mutual = 1")
    Integer countMutualFriends(@Param("userId") Long userId);

    /**
     * 仅查询关注的用户ID列表（轻量查询，不关联用户表）
     */
    @Select("SELECT following_id FROM user_follow WHERE follower_id = #{userId} AND status = 1")
    List<Long> selectFollowingIdsByFollowerId(@Param("userId") Long userId);

    /**
     * 查询用户的所有粉丝（简单信息）
     */
    @Select("SELECT " +
            "   u.id, " +
            "   u.username, " +
            "   u.nickname, " +
            "   u.avatar_url as avatarUrl, " +
            "   u.avatar_doc_id as avatarDocId, " +
            "   uf.remark, " +
            "   uf.follow_time as followTime, " +
            "   uf.is_mutual as isMutual " +
            "FROM sys_user u " +
            "INNER JOIN user_follow uf ON u.id = uf.following_id " +
            "WHERE uf.follower_id = #{userId} " +
            "   AND uf.status = 1 " +
            "   AND u.deleted = 0 " +
            "ORDER BY uf.follow_time DESC")
    List<SimpleFollowerDTO> selectAllSimpleFollowers(@Param("userId") Long userId);
}
