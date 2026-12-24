package com.example.ht.ocr.service;

import java.util.Map;

public interface TransferOcrStatsService {

    Map<String, Object> overview();

    Map<String, Object> queryUsers(int page, int size, String keyword, String status,
                                   String startTime, String endTime);

    Map<String, Object> queryProducts(int page, int size, String keyword, String userId,
                                      String productType, String ocrType);

    Map<String, Object> trend(String granularity, String startDay, String endDay);
    Map<String,Object> productPage(int page,int size,com.example.ht.ocrstats.ProductSearchFilter search);
    Map<String,Object> productPage(int page,int size,String keyword,String userId,String productType,String ocrType);
    Map<String,Object> productResults(Long taskId);
}
