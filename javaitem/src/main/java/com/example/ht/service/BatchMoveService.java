package com.example.ht.service;

import com.example.ht.dto.moveProducts.MoveRequest;
import com.example.ht.dto.moveProducts.Product;
import com.example.ht.common.PageResult;
import com.example.ht.product.dto.MoveTaskQueueOverviewVO;
import com.example.ht.product.entity.AdminTaskRecord;
import com.example.ht.product.entity.MoveConfig;
import com.fasterxml.jackson.core.JsonProcessingException;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public interface BatchMoveService {
    MoveRequest selectConfig(String resourceUrl, Long userId) throws JsonProcessingException;

    void saveConfig(MoveRequest moveRequest) throws JsonProcessingException;

    void checkMoveTask(MoveRequest moveRequest, String auto);

    void registerMoveTask(MoveRequest moveRequest, String auto);

    boolean checkMoveTaskByCache(MoveRequest moveRequest, String oneKey);

    boolean checkMoveTaskLimit(MoveRequest moveRequest);

    Map<String, Object> queryTask(Long userId, String resourceUrl);

    Map<String, Object> oneKeyMove(MoveRequest moveRequest);

    Map<String, Object> stopTask(Long userId, String resourceUrl, String oprType);

    MoveTaskQueueOverviewVO getMoveTaskQueueOverview(Long userId, String userName);

    PageResult<MoveTaskQueueOverviewVO.MoveTaskItemVO> getMoveTaskHistory(Integer page,
                                                                          Integer pageSize,
                                                                          Long userId,
                                                                          String userName,
                                                                          String taskStatus);

    void syncMove(MoveRequest request, List<Product> products, Long userId, Boolean hideContactWay, String albumId) throws IOException;

    Product applyPriceAndRemarkConfig(Product sourceProduct, MoveRequest config);

    void deleteConfig(Long userId,String resourceUrl);

    List<MoveConfig> queryUrlList(Long userId);

    AdminTaskRecord findLatestCompletedOneKeyTask(Long userId,String resourceUrl);
}
