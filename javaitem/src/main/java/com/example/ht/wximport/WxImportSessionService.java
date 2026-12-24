package com.example.ht.wximport;

import java.util.List;
import java.util.Optional;

/**
 * 微信聊天文件导入会话服务（App ↔ 小程序 一次性中转）。
 *
 * <p>实现约定（{@link com.example.ht.wximport.impl.WxImportSessionServiceImpl}）：
 * 数据存 Redis，key = {@code wx:import:session:<sessionId>}，TTL 10 分钟，进程重启不丢、多实例共享。</p>
 *
 * @author ht
 * @since 2026-10-30
 */
public interface WxImportSessionService {

    /** 会话有效期（秒）：10 分钟。足够用户在小程序里选完并上传，又不至于长期占用 */
    long SESSION_TTL_SECONDS = 600L;

    /** 一次导入最多文件数（与小程序端 chooseMessageFile 的 count 上限、搜图多选上限保持 9 张） */
    int MAX_FILES_PER_SESSION = 9;

    /**
     * 创建导入会话（App 调用，必须已登录）。
     *
     * @param userId 发起导入的 App 用户 id
     * @return 新建的会话（sessionId 已填充、status=created）
     */
    WxImportSession create(Long userId);

    /**
     * 只读会话（不消费），用于 App 轮询「小程序是否已提交」。
     *
     * @param sessionId 会话号
     * @param userId    当前 App 登录用户 id（与会话归属不一致时按"不存在"处理，避免串号）
     * @return 会话；不存在/已过期/不属于该用户时为空
     */
    Optional<WxImportSession> peek(String sessionId, Long userId);

    /**
     * 小程序提交文件：仅允许把 created 的会话推进到 committed，重复提交直接拒绝。
     *
     * @param sessionId 会话号
     * @param files     已上传的文件列表（1~9 个）
     * @return 提交成功返回 true；会话不存在/已过期/已提交过返回 false
     */
    boolean commit(String sessionId, List<WxImportFileItem> files);

    /**
     * 取回并消费会话（App 调用）：只有拿到 committed 的会话才算成功，读取后原子删除，
     * 保证同一批文件只会被取走一次。
     *
     * @param sessionId 会话号
     * @param userId    当前 App 登录用户 id
     * @return 含文件列表的会话；未提交/已过期/不属于该用户时为空
     */
    Optional<WxImportSession> consume(String sessionId, Long userId);
}
