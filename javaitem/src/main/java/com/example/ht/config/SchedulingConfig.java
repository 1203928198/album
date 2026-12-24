package com.example.ht.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/**
 * 定时任务调度配置。
 *
 * <p>{@link SchedulingConfig} 总是注册 {@code taskScheduler} Bean，供 WebSocket（NativeWebSocketConfig 等）注入使用。
 * 是否启用 Spring 的 {@code @Scheduled} 处理则由内部嵌套类 {@link ScheduledTasksEnabler} 通过
 * 开关 {@code app.scheduling.enabled}（默认 true）控制。</p>
 *
 * <p>本地开发连远程 DB 时可在 application-dev.yml 设为 false，
 * 避免十几个 @Scheduled 任务并发查表占满 HikariCP 连接池，导致接口超时。
 * 线上 / 测试环境不设此属性即可（matchIfMissing=true，默认开启）。</p>
 */
@Configuration
public class SchedulingConfig {

    /**
     * WebSocket 等模块依赖的共享 TaskScheduler，必须始终存在。
     * 标记为 @Primary 是因为 Spring 自动配置还会注册 defaultSockJsTaskScheduler /
     * messageBrokerTaskScheduler，构造方法按类型注入时需要唯一首选。
     */
    @Bean
    @Primary
    public TaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(5);
        scheduler.setThreadNamePrefix("websocket-scheduler-");
        scheduler.setAwaitTerminationSeconds(60);
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        return scheduler;
    }

    /**
     * 仅当 app.scheduling.enabled=true（默认）时启用 @Scheduled 处理。
     * 本地开发把它设为 false，可让所有 @Scheduled 静默，连接池不被定时任务占用。
     */
    @Configuration
    @ConditionalOnProperty(name = "app.scheduling.enabled", havingValue = "true", matchIfMissing = true)
    @EnableScheduling
    public static class ScheduledTasksEnabler {
    }
}