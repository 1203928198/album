package com.example.ht.ocr.service;

import java.util.Map;

public interface OcrStatsService {

    Map<String, Object> overview();

    Map<String, Object> queryUsers(int page, int size, String keyword, String status,
                                   String startTime, String endTime);

    Map<String, Object> queryProducts(int page, int size, String keyword, String userId,
                                      String productType, String ocrType);

    Map<String, Object> trend(String granularity, String startDay, String endDay);
}