package com.example.ht.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.user.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 用户Mapper接口
 * 
 * @author ht
 * @since 2024-01-01
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {

    @org.apache.ibatis.annotations.Insert("INSERT IGNORE INTO sys_user_registration_lock(identity_key) VALUES (#{key})")
    int ensureRegistrationLock(@Param("key") String key);

    @Select("SELECT identity_key FROM sys_user_registration_lock WHERE identity_key=#{key} FOR UPDATE")
    String lockRegistrationIdentity(@Param("key") String key);

    @Select("SELECT auth_version FROM sys_user WHERE id=#{userId} AND deleted=0 AND status=1")
    Long selectAuthVersion(@Param("userId") Long userId);

    @Select("SELECT * FROM sys_user WHERE phone=#{phone} AND deleted=0 LIMIT 1 FOR UPDATE")
    User selectByPhoneForUpdate(@Param("phone") String phone);

    @Select("SELECT * FROM sys_user WHERE id=#{id} AND deleted=0 LIMIT 1 FOR UPDATE")
    User selectForPasswordLogin(@Param("id") Long id);

    @Update("UPDATE sys_user SET password=#{password}, auth_version=auth_version+1, update_time=NOW() WHERE id=#{userId} AND deleted=0 AND status=1")
    int resetPasswordAndRevokeSessions(@Param("userId") Long userId, @Param("password") String password);

    @Update("UPDATE sys_user SET album_visibility = #{visibility}, album_password = NULL, update_time = NOW() WHERE id = #{userId}")
    int updateAlbumVisibilityAndClearPassword(@Param("userId") Long userId, @Param("visibility") Integer visibility);

    @Update("UPDATE sys_user SET album_visibility = #{visibility}, update_time = NOW() WHERE id = #{userId}")
    int updateAlbumVisibility(@Param("userId") Long userId, @Param("visibility") Integer visibility);

    /**
     * 更新用户名
     */
    @Update("UPDATE sys_user SET username = #{username}, update_time = NOW() WHERE id = #{userId}")
    int updateUsername(@Param("userId") Long userId, @Param("username") String username);

    /**
     * 根据openid查询用户
     *
     * @param openid 微信openid
     * @return 用户信息
     */
    @Select("SELECT * FROM sys_user WHERE openid = #{openid} AND deleted = 0 order by unionid desc limit 1")
    User selectByOpenid(@Param("openid") String openid);

    /**
     * 根据unionid查询用户
     *
     * @param unionid 微信unionid
     * @return 用户信息
     */
    @Select("SELECT * FROM sys_user WHERE unionid = #{unionid} AND deleted = 0 LIMIT 1")
    User selectByUnionid(@Param("unionid") String unionid);

    /**
     * 根据用户名查询用户
     * @param username 用户名
     */
    @Select("SELECT * FROM sys_user WHERE username = #{username} AND deleted = 0 LIMIT 1")
    User selectByUsername(@Param("username") String username);
    // 根据手机号查找用户
    @Select("SELECT * FROM sys_user WHERE phone = #{phone} AND deleted = 0")
    User selectByPhone(@Param("phone") String phone);

    // 根据邮箱查找用户
    @Select("SELECT * FROM sys_user WHERE email = #{email} AND deleted = 0")
    User selectByEmail(@Param("email") String email);

}
