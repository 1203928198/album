package com.example.ht.dto.moveProducts;

import lombok.Data;

import java.util.List;

@Data
public class TagGroup {
    private Long groupId;
    private String groupName;
    private Integer tagCount;
    private List<Long> childrenTag;  // allTags 中对应 tagId 的列表
}
