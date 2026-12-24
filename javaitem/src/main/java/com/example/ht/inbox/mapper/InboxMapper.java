package com.example.ht.inbox.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.inbox.entity.InboxItem;
import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

/**
 * 信箱Mapper
 */
@Mapper
public interface InboxMapper extends BaseMapper<InboxItem> {

    /**
     * 获取用户信箱统计信息
     *
     * @param audience 公告对象（可选，1=买家公告 2=卖家公告）。
     *                 仅作用于 item_type=4（官方公告）的 announcementUnreadCount；
     *                 null 表示不过滤，统计口径与改动前一致。
     */
    Map<String, Object> getUserInboxStats(@Param("userId") Long userId, @Param("audience") Integer audience);

    /**
     * 批量标记已读
     */
    @Update("<script>" +
            "UPDATE inbox_item SET is_read = 1, read_time = NOW() " +
            "WHERE user_id = #{userId} AND id IN " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>" +
            "#{id}" +
            "</foreach>" +
            "</script>")
    int batchMarkAsRead(@Param("userId") Long userId, @Param("ids") List<Long> ids);

    /**
     * 清理过期消息
     */
    @Delete("DELETE FROM inbox_item WHERE expire_time < NOW()")
    int cleanExpiredItems();
}