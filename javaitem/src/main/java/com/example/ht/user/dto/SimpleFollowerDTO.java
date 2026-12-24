package com.example.ht.user.dto;

import lombok.Data;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;

@Data
public class SimpleFollowerDTO {
    private Long id;
    private String username;
    private String nickname;
    private String avatarUrl;
    @JsonIgnore
    private Long avatarDocId;
    private String remark;  // 备注
    private LocalDateTime followTime; // 关注时间
    private Integer isMutual; // 是否互关
}
