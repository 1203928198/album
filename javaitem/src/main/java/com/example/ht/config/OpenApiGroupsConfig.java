package com.example.ht.config;

import org.springdoc.core.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiGroupsConfig {

    @Bean
    public GroupedOpenApi shopApi() {
        return GroupedOpenApi.builder().group("Shop").pathsToMatch("/shop/**").build();
    }

    @Bean
    public GroupedOpenApi chatApi() {
        return GroupedOpenApi.builder().group("Chat").pathsToMatch("/chat/**", "/ws/**").build();
    }

    @Bean
    public GroupedOpenApi onboardApi() {
        return GroupedOpenApi.builder().group("Onboard").pathsToMatch("/merchant/onboard/**").build();
    }

    @Bean
    public GroupedOpenApi productApi() {
        return GroupedOpenApi.builder().group("Product").pathsToMatch("/product/**","/cart/**").build();
    }

    @Bean
    public GroupedOpenApi orderApi() {
        return GroupedOpenApi.builder().group("Order").pathsToMatch("/order/**", "/payment/**").build();
    }

    @Bean
    public GroupedOpenApi walletApi() {
        return GroupedOpenApi.builder().group("Wallet").pathsToMatch("/wallet/**").build();
    }

    @Bean
    public GroupedOpenApi authApi() {
        return GroupedOpenApi.builder().group("Auth").pathsToMatch("/auth/**").build();
    }

    @Bean
    public GroupedOpenApi adminApi() {
        return GroupedOpenApi.builder().group("Admin").pathsToMatch("/admin/**").build();
    }

    @Bean
    public GroupedOpenApi UserApi() {
        return GroupedOpenApi.builder().group("User").pathsToMatch("/user/**","/feed/**").build();
    }
    @Bean
    public GroupedOpenApi inboxApi() {
        return GroupedOpenApi.builder().group("Inbox").pathsToMatch("/inbox/**").build();
    }

    @Bean
    public GroupedOpenApi virtualPayApi() {
        return GroupedOpenApi.builder().group("VirtualPay").pathsToMatch("/virtualPayment/**").build();
    }
}

