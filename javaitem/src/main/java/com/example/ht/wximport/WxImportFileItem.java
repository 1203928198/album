package com.example.ht.wximport;

import lombok.Data;

/**
 * 微信聊天文件导入会话里的单个文件。
 *
 * <p>小程序端选完文件后先上传到服务器（{@code POST /file/upload}），
 * 再把「已上传文件的访问地址」写进会话；App 端拿到 url 后下载成本地临时文件，
 * 复用既有搜图链路（{@code POST /product/searchByImage} 走 multipart 上传识别）。</p>
 *
 * <p>之所以只传 url、不传文件流：小程序与 App 之间没有直连通道，
 * 服务器上传是两端都能访问的中转点，且能天然复用现有的存储、鉴权与内容安全校验。</p>
 *
 * @author ht
 * @since 2026-10-30
 */
@Data
public class WxImportFileItem {

    /** 文件访问地址（http/https，小程序上传接口返回的 fileUrl） */
    private String url;

    /** 原始文件名（仅用于前端展示与失败提示） */
    private String name;

    /** 文件大小（字节，可为空；用于 App 端预判是否超限） */
    private Long size;

    /** 媒体类型：image / video（视频取封面帧搜图，与既有 chooseMessageFile 口径一致） */
    private String mediaType;
}
