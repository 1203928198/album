package com.example.ht.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.entity.MessageInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 消息信息Mapper
 */
@Mapper
public interface MessageInfoMapper extends BaseMapper<MessageInfo> {

    /**
     * 根据用户ID分页查询消息
     */
    @Select("SELECT * FROM message_info WHERE user_id = #{userId} ORDER BY create_time DESC")
    Page<MessageInfo> selectByUserId(Page<MessageInfo> page, @Param("userId") Long userId);

    /**
     * 根据用户ID和消息类型查询
     */
    @Select("SELECT * FROM message_info WHERE user_id = #{userId} AND message_type = #{messageType} ORDER BY create_time DESC")
    List<MessageInfo> selectByUserIdAndType(@Param("userId") Long userId, @Param("messageType") Integer messageType);

    /**
     * 获取用户未读消息数量
     */
    @Select("SELECT COUNT(*) FROM message_info WHERE user_id = #{userId} AND is_read = 0")
    Integer countUnreadMessages(@Param("userId") Long userId);

    /**
     * 获取用户某种类型的未读消息数量
     */
    @Select("SELECT COUNT(*) FROM message_info WHERE user_id = #{userId} AND message_type = #{messageType} AND is_read = 0")
    Integer countUnreadMessagesByType(@Param("userId") Long userId, @Param("messageType") Integer messageType);

    /**
     * 批量标记消息为已读
     */
    @Select("<script>" +
            "UPDATE message_info SET is_read = 1, read_time = NOW() " +
            "WHERE id IN " +
            "<foreach item='id' collection='ids' open='(' separator=',' close=')'>" +
            "#{id}" +
            "</foreach>" +
            " AND user_id = #{userId}" +
            "</script>")
    int batchMarkAsRead(@Param("userId") Long userId, @Param("ids") List<Long> ids);

    /**
     * 标记所有消息为已读
     */
    @Select("UPDATE message_info SET is_read = 1, read_time = NOW() WHERE user_id = #{userId} AND is_read = 0")
    int markAllAsRead(@Param("userId") Long userId);

    /**
     * 删除过期消息
     */
    @Select("DELETE FROM message_info WHERE create_time < #{expireTime}")
    int deleteExpiredMessages(@Param("expireTime") LocalDateTime expireTime);
}