package com.example.ht.storage.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;
import java.util.Map;

/** 商品分页不计算全量 count，清理文档独立于商品展示媒体。 */
@Data
@AllArgsConstructor
public class CleanupProductPageDTO {
    private List<Item> items;
    private int page;
    private int size;
    private boolean hasMore;

    /** 仅新查询取真实 ext 参与清理大小估算，不改变旧 DTO 或向客户端增加字段。 */
    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class DocRow extends CleanupImageDTO {
        @JsonIgnore
        private String ext;
    }

    @Data
    @AllArgsConstructor
    public static class Item {
        private Map<String, Object> product;
        private List<CleanupImageDTO> cleanupDocs;
    }
}
