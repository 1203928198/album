package com.example.ht.payment.retry;

import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * 退避策略解析器：按名称解析策略实现
 */
@Component
public class BackoffStrategyResolver {

    private final Map<String, BackoffStrategy> strategies = new HashMap<>();

    public BackoffStrategyResolver() {
        register(new LinearBackoffStrategy());
        register(new ExponentialBackoffStrategy());
    }

    public void register(BackoffStrategy strategy) {
        strategies.put(strategy.name().toLowerCase(), strategy);
    }

    public BackoffStrategy resolveOrDefault(String name, String defaultName) {
        if (name == null || name.isEmpty()) {
            return strategies.getOrDefault(defaultName, new LinearBackoffStrategy());
        }
        return strategies.getOrDefault(name.toLowerCase(),
                strategies.getOrDefault(defaultName, new LinearBackoffStrategy()));
    }
}

