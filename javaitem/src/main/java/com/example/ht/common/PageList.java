package com.example.ht.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageList<T> {
    private long total;
    private long page;
    private long size;
    private List<T> list;

    public static <T> PageList<T> of(long total, long page, long size, List<T> list) {
        return new PageList<>(total, page, size, list);
    }
}

