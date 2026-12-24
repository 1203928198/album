package com.example.ht.dto;

import lombok.Data;

/**
 * 本地文件分页列表项 DTO（GET /admin/local-file/page 的 items 元素）
 *
 * <p>字段对齐管理端 <code>src/views/file/index.vue:29-34</code> 的表格列
 * （id/type/name/size/updateTime），并额外给出 <b>path</b> 与 <b>url</b>：
 * <ul>
 *   <li>{@code path} 是落盘绝对路径（Unix 风格），可直接回传给既有
 *       <code>DELETE /local-file/delete?filePath=</code>（LocalFileUploadController.java:414-415）
 *       与 <code>POST /local-file/move</code>，因此列表项具备“可被删除/移动”的定位信息；</li>
 *   <li>{@code url} 由 LocalFileUploadService#getFileUrl 生成，供页面直接预览。</li>
 * </ul>
 * {@code id} 不在文件系统里存在，取「规范化绝对路径」的 SHA-256 前 16 位十六进制：
 * 同一路径稳定不变、可作为表格 row-key 与前端选中标识（重命名后 id 会变，属可接受口径）。</p>
 *
 * <p>注：管理端表格还有一列 {@code createBy}（创建人），文件系统本身不记录上传者，
 * 若要填充需反查 sys_doc.user_id（按 localKey 匹配），本次未做，见修复报告“未验证点”。</p>
 *
 * @author ht
 * @since 2024-01-01
 */
@Data
public class LocalFileItemDTO {

    /**
     * 稳定标识：规范化绝对路径的 SHA-256 前16位十六进制
     */
    private String id;

    /**
     * 文件名（含扩展名）
     */
    private String name;

    /**
     * 落盘绝对路径（Unix 风格，可直接用于 /local-file/delete 的 filePath）
     */
    private String path;

    /**
     * 文件访问URL
     */
    private String url;

    /**
     * 文件类型：扩展名（不含点，小写）；无扩展名时为 unknown
     */
    private String type;

    /**
     * 文件大小（字节）
     */
    private Long size;

    /**
     * 更新时间：yyyy-MM-dd HH:mm:ss
     */
    private String updateTime;
}
