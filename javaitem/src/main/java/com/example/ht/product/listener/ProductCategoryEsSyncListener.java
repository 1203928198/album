//package com.example.ht.product.listener;
//
//import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
//import com.example.ht.product.entity.ProductCategory;
//import com.example.ht.product.mapper.ProductCategoryMapper;
//import com.example.ht.product.service.ProductCategoryEsService;
//import lombok.RequiredArgsConstructor;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.boot.context.event.ApplicationReadyEvent;
//import org.springframework.context.ApplicationListener;
//import org.springframework.stereotype.Component;
//
//import java.util.List;
//
///**
// * 应用启动后自动同步商品分类到 ES
// */
//@Slf4j
//@Component
//@RequiredArgsConstructor
//public class ProductCategoryEsSyncListener implements ApplicationListener<ApplicationReadyEvent> {
//
//    private final ProductCategoryEsService categoryEsService;
//    private final ProductCategoryMapper categoryMapper;
//
//    @Override
//    public void onApplicationEvent(ApplicationReadyEvent event) {
//        // 临时禁用：ES 9.4.3 与 Spring Boot 2.7 的 Elasticsearch 客户端（7.17.x）不兼容
//        // 分类查询将直接使用数据库，不影响业务功能
//        log.warn("商品分类ES同步已禁用（ES 9.4.3 与当前客户端版本不兼容），分类查询将使用数据库");
//        return;
//
//        // 原有同步逻辑保留，待升级 Spring Boot 3.x 或降级 ES 到 7.17.x 后再启用
//        /*
//        // 仅在开发环境自动同步，生产环境通过接口手动触发
//        String profile = event.getApplicationContext().getEnvironment().getProperty("spring.profiles.active");
//        if (!"dev".equals(profile)) {
//            log.info("非开发环境，跳过自动同步商品分类到ES");
//            return;
//        }
//
//        try {
//            log.info("应用启动完成，准备同步商品分类到ES");
//
//            // 查询所有分类，按ID升序
//            LambdaQueryWrapper<ProductCategory> wrapper = new LambdaQueryWrapper<>();
//            wrapper.orderByAsc(ProductCategory::getId);
//            List<ProductCategory> categories = categoryMapper.selectList(wrapper);
//
//            if (categories.isEmpty()) {
//                log.info("数据库中没有商品分类，跳过同步");
//                return;
//            }
//
//            log.info("开始同步商品分类到ES，总数: {}", categories.size());
//
//            // 批量同步到ES
//            categoryEsService.syncCategories(categories);
//
//            log.info("商品分类同步到ES完成，共同步 {} 条", categories.size());
//
//        } catch (Exception e) {
//            log.error("启动时同步商品分类到ES失败", e);
//        }
//    }
//}
