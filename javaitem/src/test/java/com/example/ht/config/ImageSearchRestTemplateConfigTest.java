package com.example.ht.config;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.http.client.OkHttp3ClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;

class ImageSearchRestTemplateConfigTest {

    @Test
    void keepsGlobalClientPrimaryAndCreatesDedicatedPooledImageSearchClient() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(
                ImageSearchClientConfig.class,
                RestTemplateConfig.class,
                ImageSearchRestTemplateConfig.class
        )) {
            Map<String, RestTemplate> clients = context.getBeansOfType(RestTemplate.class);
            RestTemplate globalClient = context.getBean(RestTemplate.class);
            RestTemplate imageSearchClient = context.getBean("imageSearchRestTemplate", RestTemplate.class);

            assertEquals(2, clients.size());
            assertNotSame(globalClient, imageSearchClient);
            assertInstanceOf(OkHttp3ClientHttpRequestFactory.class, imageSearchClient.getRequestFactory());
        }
    }
}
