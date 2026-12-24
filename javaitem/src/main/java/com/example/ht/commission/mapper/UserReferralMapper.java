package com.example.ht.commission.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.commission.entity.UserReferral;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 用户推荐关系Mapper
 * 
 * @author Sky
 * @since 2025-10-17
 */
@Mapper
public interface UserReferralMapper extends BaseMapper<UserReferral> {

    /**
     * 根据推荐码查询用户
     */
    @Select("SELECT * FROM user_referral WHERE referral_code = #{referralCode} AND status = 1")
    UserReferral selectByReferralCode(@Param("referralCode") String referralCode);

    /**
     * 根据用户ID查询推荐关系
     */
    @Select("SELECT * FROM user_referral WHERE user_id = #{userId}")
    UserReferral selectByUserId(@Param("userId") Long userId);

    /**
     * 统计直推人数
     */
    @Select("SELECT COUNT(*) FROM user_referral WHERE referrer_id = #{userId} AND level = 1 AND status = 1")
    Integer countDirectReferrals(@Param("userId") Long userId);

    /**
     * 统计间推人数
     */
    @Select("SELECT COUNT(*) FROM user_referral WHERE FIND_IN_SET(#{userId}, referral_path) AND level = 2 AND status = 1")
    Integer countIndirectReferrals(@Param("userId") Long userId);

    /**
     * 查询直推用户列表
     */
    @Select("SELECT r.*, u.nickname, u.avatar_name FROM user_referral r " +
            "LEFT JOIN sys_user u ON r.user_id = u.id " +
            "WHERE r.referrer_id = #{userId} AND r.level = 1 AND r.status = 1 " +
            "ORDER BY r.bind_time DESC LIMIT #{limit}")
    java.util.List<java.util.Map<String, Object>> selectDirectReferrals(@Param("userId") Long userId, @Param("limit") Integer limit);

    /**
     * 分页查询直推用户列表
     */
    @Select("SELECT r.*, u.nickname, u.avatar_name FROM user_referral r " +
            "LEFT JOIN sys_user u ON r.user_id = u.id " +
            "WHERE r.referrer_id = #{userId} AND r.level = 1 AND r.status = 1 " +
            "ORDER BY r.bind_time DESC LIMIT #{offset}, #{size}")
    java.util.List<java.util.Map<String, Object>> selectDirectReferralsPage(@Param("userId") Long userId, @Param("offset") Integer offset, @Param("size") Integer size);

    /**
     * 统计指定时间段新增推荐人数
     */
    @Select("SELECT COUNT(*) FROM user_referral WHERE create_time >= #{startTime} AND create_time < #{endTime}")
    Integer countNewReferrals(@Param("startTime") java.time.LocalDateTime startTime, @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * 统计指定时间段新增直推人数
     */
    @Select("SELECT COUNT(*) FROM user_referral WHERE level = 1 AND create_time >= #{startTime} AND create_time < #{endTime}")
    Integer countNewDirectReferrals(@Param("startTime") java.time.LocalDateTime startTime, @Param("endTime") java.time.LocalDateTime endTime);

    /**
     * 统计指定时间段新增间推人数
     */
    @Select("SELECT COUNT(*) FROM user_referral WHERE level = 2 AND create_time >= #{startTime} AND create_time < #{endTime}")
    Integer countNewIndirectReferrals(@Param("startTime") java.time.LocalDateTime startTime, @Param("endTime") java.time.LocalDateTime endTime);
}

