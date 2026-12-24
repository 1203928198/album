package com.example.ht.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class IndexCountDto {

    private Long followerCount;
    private Long toDayProductCount;
    private Long meProductCount;

}
