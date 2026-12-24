-- 聊天消息表索引优化脚本
-- 为支持多种分页策略而设计的复合索引

USE ht_db;

-- 1. 删除可能存在的旧索引
DROP INDEX IF EXISTS idx_session_id ON chat_message;
DROP INDEX IF EXISTS idx_from_user_id ON chat_message;
DROP INDEX IF EXISTS idx_to_user_id ON chat_message;
DROP INDEX IF EXISTS idx_create_time ON chat_message;
DROP INDEX IF EXISTS idx_is_read ON chat_message;

-- 2. 创建优化的复合索引

-- 核心分页索引：支持基于ID的游标分页（最常用）
-- 索引列顺序：session_id(等值) -> id(排序)
CREATE INDEX idx_session_id_id ON chat_message (session_id, id DESC);

-- 时间游标分页索引：支持基于时间的游标分页
-- 索引列顺序：session_id(等值) -> create_time(排序) -> id(排序，处理时间相同的情况)
CREATE INDEX idx_session_time_id ON chat_message (session_id, create_time DESC, id DESC);

-- 混合查询索引：支持复杂查询条件
-- 索引列顺序：session_id(等值) -> create_time(范围/排序) -> is_read(过滤) -> id(排序)
CREATE INDEX idx_session_time_read_id ON chat_message (session_id, create_time DESC, is_read, id DESC);

-- 用户消息查询索引：支持用户维度的消息查询
-- 发送者维度索引
CREATE INDEX idx_from_user_time ON chat_message (from_user_id, create_time DESC);
-- 接收者维度索引（用于未读消息查询）
CREATE INDEX idx_to_user_read_time ON chat_message (to_user_id, is_read, create_time DESC);

-- 消息去重索引：支持幂等性检查
-- 索引列顺序：from_user_id + client_msg_id 的唯一性检查
CREATE INDEX idx_from_client_msg ON chat_message (from_user_id, client_msg_id);

-- server_msg_id 的唯一索引（如果还没有）
CREATE UNIQUE INDEX uk_server_msg_id ON chat_message (server_msg_id);

-- 3. 会话表索引优化

-- 用户会话查询索引：支持用户会话列表查询
CREATE INDEX idx_user_a_lastmsg ON chat_session (user_a, last_msg_time DESC);
CREATE INDEX idx_user_b_lastmsg ON chat_session (user_b, last_msg_time DESC);

-- 复合用户查询索引：支持用户A或用户B的查询
-- 注意：MySQL无法很好地优化OR查询，可能需要UNION
-- 为了优化sessions查询，我们创建一个覆盖索引
CREATE INDEX idx_users_lastmsg ON chat_session (user_a, user_b, last_msg_time DESC);

-- 4. 索引使用说明和查询示例

/*
索引使用场景说明：

1. idx_session_id_id
   - 场景：基于ID的游标分页（默认历史查询）
   - 查询：SELECT * FROM chat_message WHERE session_id = ? AND id < ? ORDER BY id DESC LIMIT 20
   - 特点：最快的分页方式，适合90%的历史查询场景

2. idx_session_time_id  
   - 场景：基于时间的游标分页
   - 查询：SELECT * FROM chat_message WHERE session_id = ? AND create_time < ? ORDER BY create_time DESC, id DESC LIMIT 20
   - 特点：时间范围查询，处理时间戳相同的边界情况

3. idx_session_time_read_id
   - 场景：混合条件查询（如查询未读消息、特定时间段等）
   - 查询：SELECT * FROM chat_message WHERE session_id = ? AND create_time >= ? AND is_read = 0 ORDER BY create_time DESC
   - 特点：支持复杂筛选条件

4. idx_from_user_time / idx_to_user_read_time
   - 场景：用户维度查询（如获取用户发送的消息、未读消息补偿等）
   - 查询：SELECT * FROM chat_message WHERE to_user_id = ? AND create_time > ? ORDER BY create_time ASC
   - 特点：支持重连补偿、用户统计等功能

5. idx_from_client_msg
   - 场景：消息去重检查
   - 查询：SELECT * FROM chat_message WHERE from_user_id = ? AND client_msg_id = ? LIMIT 1
   - 特点：快速幂等性检查

性能优化建议：

1. 游标分页 vs 偏移分页
   - 游标分页：WHERE id < ? ORDER BY id DESC LIMIT 20 （推荐）
   - 偏移分页：ORDER BY id DESC LIMIT 20 OFFSET 1000 （避免使用）

2. 索引覆盖查询
   - 尽量让索引包含所有需要的列，避免回表查询
   - 如果只需要ID和时间，可以直接从索引获取

3. 分区策略（可选）
   - 对于超大表，可考虑按session_id进行分区
   - 或按create_time进行时间分区

4. 查询缓存
   - 热点会话的消息数量缓存到Redis
   - 最近访问的会话预热索引缓存
*/

-- 5. 查询性能测试语句（可选执行）

-- 测试基本分页性能
-- EXPLAIN SELECT * FROM chat_message WHERE session_id = 'S1_2' ORDER BY id DESC LIMIT 20;

-- 测试时间游标分页性能  
-- EXPLAIN SELECT * FROM chat_message WHERE session_id = 'S1_2' AND create_time < NOW() ORDER BY create_time DESC, id DESC LIMIT 20;

-- 测试混合条件查询性能
-- EXPLAIN SELECT * FROM chat_message WHERE session_id = 'S1_2' AND create_time >= DATE_SUB(NOW(), INTERVAL 1 DAY) AND is_read = 0 ORDER BY create_time DESC;

-- 6. 索引维护建议

/*
定期维护建议：

1. 索引统计信息更新
   ANALYZE TABLE chat_message;
   ANALYZE TABLE chat_session;

2. 索引碎片整理（当数据量很大时）
   OPTIMIZE TABLE chat_message;

3. 监控慢查询
   - 启用慢查询日志
   - 监控执行时间超过100ms的查询
   - 分析查询计划，确保索引被正确使用

4. 索引使用率监控
   - 定期检查索引的使用频率
   - 删除未使用的索引以减少维护开销
*/