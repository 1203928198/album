package com.example.ht.newdata.dto;

import lombok.Data;

@Data
public class ProductFetchConfigDTO {
    private String apiBase;
    private String newApiBase;
    private String searchApiBase;
    private String tagsApi;
    private String cookie;
}
