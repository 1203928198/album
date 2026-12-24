package com.example.ht.storage.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.storage.entity.UserStoragePurchase;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface UserStoragePurchaseMapper extends BaseMapper<UserStoragePurchase> {

    /**
     * 查询用户生效中且未过期的扩容总字节数
     */
    @Select("SELECT COALESCE(SUM(storage_bytes), 0) FROM user_storage_purchase " +
            "WHERE user_id = #{userId} AND status = 1 AND expire_time > NOW()")
    long sumActiveStorageBytes(@Param("userId") Long userId);

    /**
     * 查询用户生效中且未过期的最晚到期时间
     */
    @Select("SELECT MAX(expire_time) FROM user_storage_purchase " +
            "WHERE user_id = #{userId} AND status = 1 AND expire_time > NOW()")
    LocalDateTime selectLatestExpireTime(@Param("userId") Long userId);

    /**
     * 查询已过期但状态仍为生效中的记录
     */
    @Select("SELECT * FROM user_storage_purchase WHERE status = 1 AND expire_time <= NOW()")
    List<UserStoragePurchase> selectExpiredActivePurchases();

    /**
     * 批量标记过期
     */
    @Update("<script>" +
            "UPDATE user_storage_purchase SET status = 0, update_time = NOW() " +
            "WHERE id IN " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>" +
            "#{id}" +
            "</foreach>" +
            "</script>")
    int batchMarkExpired(@Param("ids") List<Long> ids);
}
