package com.example.ht.imagesearch.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.imagesearch.entity.ImageSearchServiceConfig;

import java.util.List;
import java.util.Map;

public interface ImageSearchServiceConfigService extends IService<ImageSearchServiceConfig> {

    List<ImageSearchServiceConfig> listAll();

    ImageSearchServiceConfig createConfig(ImageSearchServiceConfig config);

    ImageSearchServiceConfig updateConfig(Long id, ImageSearchServiceConfig config);

    void deleteConfig(Long id);

    void testConnection(Long id);

    Map<String, Object> getStatus(Long id);
}
