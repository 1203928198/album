package com.example.ht.wximport;

import lombok.Data;

import java.util.List;

/**
 * 小程序「确认导入」请求体。
 *
 * <p>小程序导入页在用户点「确认导入」时调用 {@code POST /wx/import-session/{sessionId}/commit}，
 * 把已经上传到服务器的文件地址列表提交上来；App 端随后按会话号取回。</p>
 *
 * <p>该接口不要求 App 登录态（小程序端未必与 App 同一 token），
 * 安全性由「会话号 32 位随机、10 分钟过期、状态只能从 created 前进一次」三件事共同保证：
 * 会话号泄漏也只能往<b>已存在的那个会话</b>里塞文件，而 App 端取回时还会校验 userId。</p>
 *
 * @author ht
 * @since 2026-10-30
 */
@Data
public class WxImportCommitRequest {

    /** 小程序上传完成后的文件列表（1~9 个，顺序即用户选择的顺序） */
    private List<WxImportFileItem> files;
}
