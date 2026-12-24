package com.example.ht.wximport;

import lombok.Data;

/**
 * 微信聊天文件导入会话。
 *
 * <p><b>为什么需要它</b>：App 端没有微信的「从聊天选择文件」能力（微信未开放该接口），
 * 只有小程序端有 {@code wx.chooseMessageFile}。因此 App 采取「借道自家小程序」的方案：
 * App 唤起微信打开本系统的小程序导入页 → 用户在小程序里选聊天文件 → 小程序上传到服务器 →
 * App 回前台后取回这批文件做搜图。两端之间需要一个<b>服务端共享的中转</b>，就是本对象。</p>
 *
 * <p><b>为什么存 Redis 而不是建表</b>：会话生命周期只有 10 分钟、一次性消费、量大且过期即弃，
 * 属于缓存语义；存 Redis 不需要 DDL、不需要清理定时任务，多实例天然共享
 * （参见 {@code UrlSchemeConfigServiceImpl} 的既有写法）。</p>
 *
 * <p><b>状态流转</b>：{@link #STATUS_CREATED}（App 创建）→ {@link #STATUS_COMMITTED}
 * （小程序提交文件）→ 被 App 取走即删除（消费）。</p>
 *
 * @author ht
 * @since 2026-10-30
 */
@Data
public class WxImportSession {

    /** App 创建、等待小程序提交文件 */
    public static final String STATUS_CREATED = "created";

    /** 小程序已提交文件，等待 App 取回 */
    public static final String STATUS_COMMITTED = "committed";

    /** 会话号（32 位随机十六进制，不可猜；既是 Redis key 的后缀，也是唤起小程序时带的参数） */
    private String sessionId;

    /** 发起导入的 App 登录用户 id（App 取回时校验，防止串号） */
    private Long userId;

    /** 会话状态：created / committed */
    private String status = STATUS_CREATED;

    /** 小程序上传后的文件列表（url 为服务器可访问地址，App 下载后走既有搜图上传链路） */
    private java.util.List<WxImportFileItem> files = new java.util.ArrayList<>();

    /** 创建时间戳（毫秒），用于计算剩余 TTL，避免小程序提交时把有效期重置 */
    private Long createdAt;
}
