package com.example.ht.dto;

import lombok.Data;

/**
 * 文本内容上传（PEM 证书/私钥）数据传输对象
 * <p>
 * 用于把证书/私钥文本粘贴输入替换为"文件上传"场景：后端将文本按固定文件名转存到
 * 本地上传目录并登记 sys_doc，返回与 {@link LocalFileUploadResultDTO} 一致的结果，
 * 使既有部署器（按 docId 读取文件）无需改动即可使用。
 * </p>
 */
@Data
public class LocalFileTextUploadDTO {

    /**
     * PEM 文本内容（证书或私钥），必填
     */
    private String content;

    /**
     * 业务场景（可选）：certificate=域名证书，private_key=证书私钥。
     * 与 path 二选一，path 显式传入时优先于 scene。
     */
    private String scene;

    /**
     * 文件存储子目录（可选），沿用现有 /local-file 的路径规则，
     * 例如 cert/shop-domain、cert/shop-domain-private
     */
    private String path;

    /**
     * 原始文件名/显示名（可选），默认按当前时间生成 {yyyyMMddHHmmss}.pem
     */
    private String originalName;

    /**
     * 来源类型（可选，用于区分图片来源，兼容现有上传参数）
     */
    private Integer sourceType;
}
