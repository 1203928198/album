package com.example.ht.wechat.mapper;

import com.example.ht.wechat.official.OfficialAccountSubscriber;

import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface OfficialAccountSubscriberMapper {
    @Select("SELECT unionid FROM sys_user WHERE id=#{userId} AND deleted=0")
    String findUserUnionId(@Param("userId") Long userId);

    @Select("SELECT open_id FROM wechat_official_subscriber WHERE app_id=#{appId} " +
            "AND union_id=#{unionId} AND subscribed=1 LIMIT 2")
    List<String> findSubscribedOpenIds(@Param("appId") String appId, @Param("unionId") String unionId);

    // 微信会重推事件。保留最新事件，避免迟到的关注事件覆盖已取消关注的状态。
    @Insert("INSERT INTO wechat_official_subscriber(app_id,open_id,union_id,subscribed,event_time) " +
            "VALUES(#{appId},#{openId},#{unionId},#{subscribed},#{eventTime}) ON DUPLICATE KEY UPDATE " +
            "union_id=IF(VALUES(event_time)>=event_time,COALESCE(VALUES(union_id),union_id),union_id), " +
            "subscribed=IF(VALUES(event_time)>event_time OR " +
            "(VALUES(event_time)=event_time AND VALUES(subscribed)=0),VALUES(subscribed),subscribed), " +
            "event_time=GREATEST(event_time,VALUES(event_time)),update_time=CURRENT_TIMESTAMP")
    int saveSubscription(OfficialAccountSubscriber subscriber);
}
