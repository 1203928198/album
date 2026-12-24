package com.example.ht.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageResult<T> {
    private List<T> items;
    private Long nextCursor; // 游标分页：返回下一页起始ID（可为空）
    /** 复合排序游标，适用于按时间/热度排序的 ES search_after 分页。 */
    private String nextPageToken;

    // 兼容传统分页
    private Long total; // 总条数
    private Integer page; // 当前页码
    private Integer size; // 每页大小

    // 扩展：兼容传统分页的构造（total/page/size）
    public PageResult(List<T> items, long total, long page, long size) {
        this.items = items;
        this.nextCursor = null; // 传统分页暂不使用游标
        this.nextPageToken = null;
        this.total = total;
        this.page = (int) page;
        this.size = (int) size;
    }

    public PageResult(List<T> items, Long nextCursor) {
        this.items = items;
        this.nextCursor = nextCursor;
        this.nextPageToken = null;
    }

    public static <T> PageResult<T> of(List<T> items, Long nextCursor) {
        return new PageResult<>(items, nextCursor);
    }
}

