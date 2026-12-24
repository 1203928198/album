package com.example.ht.dto;

import lombok.Data;

import java.util.List;

@Data
public class BatchUpdatePushViewDto {

    private List<Long> ids;
    private Integer pushView;

}
