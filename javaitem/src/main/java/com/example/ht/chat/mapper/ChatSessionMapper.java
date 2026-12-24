package com.example.ht.chat.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.chat.entity.ChatSession;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ChatSessionMapper extends BaseMapper<ChatSession> {

    /**
     * 用户视角"可见会话"过滤条件（按用户隐藏会话功能，V20260921 迁移新增 hidden_a / hidden_b）。
     *
     * <p>语义与微信一致：自己那侧 hidden=1 的会话只对自己不可见，对方不受影响；
     * 对方发来新消息时接收方那一侧会被重新置 0，会话恢复显示。</p>
     *
     * <p>用法（MyBatis-Plus）：<code>wrapper.apply(ChatSessionMapper.VISIBLE_SESSION_PREDICATE, userId)</code>，
     * {0} 由 MyBatis-Plus 绑定为预编译参数，不存在 SQL 注入风险。</p>
     */
    String VISIBLE_SESSION_PREDICATE =
            "((user_a = {0} AND hidden_a = 0) OR (user_b = {0} AND hidden_b = 0))";
}

