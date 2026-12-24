package com.example.ht.newdata.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ProductFetchConfigVO {
    private String apiBase;
    private String newApiBase;
    private String searchApiBase;
    private String tagsApi;
    private String cookie;
}
