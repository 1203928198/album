package com.example.ht.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

/**
 * RabbitMQ配置类
 * 步骤1: 定义交换机和队列
 * 步骤2: 配置绑定关系
 * 步骤3: 配置消息转换器支持Java8时间类型
 */
@Configuration
@EnableRabbit
public class RabbitMQConfig {

    @Value("${shop-stat.reconcile.concurrent-consumers:2}")
    private int reconcileConcurrentConsumers;

    @Value("${shop-stat.reconcile.max-concurrent-consumers:4}")
    private int reconcileMaxConcurrentConsumers;

    @Value("${shop-stat.reconcile.prefetch:8}")
    private int reconcilePrefetch;

    // 关注事件配置
    public static final String FOLLOW_QUEUE = "user.follow.queue";
    public static final String FOLLOW_EXCHANGE = "user.follow.exchange";
    public static final String FOLLOW_ROUTING_KEY = "user.follow";

    // 在线状态配置
    public static final String ONLINE_QUEUE = "user.online.queue";
    public static final String ONLINE_EXCHANGE = "user.online.exchange";
    public static final String ONLINE_ROUTING_KEY = "user.online";

    // 店铺访问统计配置（削峰填谷：请求只写 Redis，消费端批量落库）
    public static final String VISIT_QUEUE = "shop.visit.queue";
    public static final String VISIT_EXCHANGE = "shop.visit.exchange";
    public static final String VISIT_ROUTING_KEY = "shop.visit";
    // 死信队列：批量消费失败的消息进 DLQ 告警，避免无限重试拖垮连接
    public static final String VISIT_DEAD_QUEUE = "shop.visit.dead.queue";
    public static final String VISIT_DEAD_EXCHANGE = "shop.visit.dead.exchange";
    public static final String VISIT_DEAD_ROUTING_KEY = "shop.visit.dead";

    // 统计对账配置（4.1/4.3：对账消息进 MQ，幂等键 + TTL + 死信队列）
    public static final String RECONCILE_QUEUE = "shop.reconcile.queue";
    public static final String RECONCILE_EXCHANGE = "shop.reconcile.exchange";
    public static final String RECONCILE_ROUTING_KEY = "shop.reconcile";
    public static final String RECONCILE_DEAD_QUEUE = "shop.reconcile.dead.queue";
    public static final String RECONCILE_DEAD_EXCHANGE = "shop.reconcile.dead.exchange";
    public static final String RECONCILE_DEAD_ROUTING_KEY = "shop.reconcile.dead";

    // 店铺统计增量配置（商品增删改/迁移 → AFTER_COMMIT 投递 MQ，消费端更新 shop_stat + Redis + 从库聚合小表）
    public static final String STAT_INC_QUEUE = "shop.stat.inc.queue";
    public static final String STAT_INC_EXCHANGE = "shop.stat.inc.exchange";
    public static final String STAT_INC_ROUTING_KEY = "shop.stat.inc";
    public static final String STAT_INC_DEAD_QUEUE = "shop.stat.inc.dead.queue";
    public static final String STAT_INC_DEAD_EXCHANGE = "shop.stat.inc.dead.exchange";
    public static final String STAT_INC_DEAD_ROUTING_KEY = "shop.stat.inc.dead";

    public static final String ATTR_SYNC_QUEUE = "move.attr.sync.queue";
    public static final String ATTR_SYNC_EXCHANGE = "move.attr.sync.exchange";
    public static final String ATTR_SYNC_ROUTING_KEY = "move.attr.sync";
    public static final String ATTR_SYNC_DEAD_QUEUE = "move.attr.sync.dead.queue";
    public static final String ATTR_SYNC_DEAD_EXCHANGE = "move.attr.sync.dead.exchange";
    public static final String ATTR_SYNC_DEAD_ROUTING_KEY = "move.attr.sync.dead";

    // 关注相关配置
    @Bean
    public Queue followQueue() {
        return new Queue(FOLLOW_QUEUE, true);
    }

    @Bean
    public TopicExchange followExchange() {
        return new TopicExchange(FOLLOW_EXCHANGE);
    }

    @Bean
    public Binding followBinding(Queue followQueue, TopicExchange followExchange) {
        return BindingBuilder.bind(followQueue).to(followExchange).with(FOLLOW_ROUTING_KEY);
    }

    // 在线状态相关配置
    @Bean
    public Queue onlineQueue() {
        return new Queue(ONLINE_QUEUE, true);
    }

    @Bean
    public TopicExchange onlineExchange() {
        return new TopicExchange(ONLINE_EXCHANGE);
    }

    @Bean
    public Binding onlineBinding(Queue onlineQueue, TopicExchange onlineExchange) {
        return BindingBuilder.bind(onlineQueue).to(onlineExchange).with(ONLINE_ROUTING_KEY);
    }

    // 店铺访问相关配置
    @Bean
    public Queue visitQueue() {
        // 消费失败进 DLQ，不无限 requeue 拖垮连接池
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", VISIT_DEAD_EXCHANGE);
        args.put("x-dead-letter-routing-key", VISIT_DEAD_ROUTING_KEY);
        return new Queue(VISIT_QUEUE, true, false, false, args);
    }

    @Bean
    public TopicExchange visitExchange() {
        return new TopicExchange(VISIT_EXCHANGE);
    }

    @Bean
    public Binding visitBinding(Queue visitQueue, TopicExchange visitExchange) {
        return BindingBuilder.bind(visitQueue).to(visitExchange).with(VISIT_ROUTING_KEY);
    }

    @Bean
    public Queue visitDeadQueue() {
        return new Queue(VISIT_DEAD_QUEUE, true);
    }

    @Bean
    public DirectExchange visitDeadExchange() {
        return new DirectExchange(VISIT_DEAD_EXCHANGE);
    }

    @Bean
    public Binding visitDeadBinding(Queue visitDeadQueue, DirectExchange visitDeadExchange) {
        return BindingBuilder.bind(visitDeadQueue).to(visitDeadExchange).with(VISIT_DEAD_ROUTING_KEY);
    }

    // 统计对账相关配置
    @Bean
    public Queue reconcileQueue() {
        // TTL：消费端长时间不可用时消息过期进 DLQ 告警；对账失败也进 DLQ
        Map<String, Object> args = new HashMap<>();
        args.put("x-message-ttl", 10 * 60 * 1000); // 10 分钟
        args.put("x-dead-letter-exchange", RECONCILE_DEAD_EXCHANGE);
        args.put("x-dead-letter-routing-key", RECONCILE_DEAD_ROUTING_KEY);
        return new Queue(RECONCILE_QUEUE, true, false, false, args);
    }

    @Bean
    public TopicExchange reconcileExchange() {
        return new TopicExchange(RECONCILE_EXCHANGE);
    }

    @Bean
    public Binding reconcileBinding(Queue reconcileQueue, TopicExchange reconcileExchange) {
        return BindingBuilder.bind(reconcileQueue).to(reconcileExchange).with(RECONCILE_ROUTING_KEY);
    }

    @Bean
    public Queue reconcileDeadQueue() {
        return new Queue(RECONCILE_DEAD_QUEUE, true);
    }

    @Bean
    public DirectExchange reconcileDeadExchange() {
        return new DirectExchange(RECONCILE_DEAD_EXCHANGE);
    }

    @Bean
    public Binding reconcileDeadBinding(Queue reconcileDeadQueue, DirectExchange reconcileDeadExchange) {
        return BindingBuilder.bind(reconcileDeadQueue).to(reconcileDeadExchange).with(RECONCILE_DEAD_ROUTING_KEY);
    }

    /**
     * 统计对账消费工厂（有限并发）。
     *
     * <p>单店重建按店铺隔离且幂等，允许受控并发以消化积压；生产者同时为同一店铺
     * 设置短窗口排队槽位，避免重复消息放大。消费失败进 DLQ，由运维处置。</p>
     */
    @Bean("reconcileContainerFactory")
    public SimpleRabbitListenerContainerFactory reconcileContainerFactory(
            ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        int consumers = Math.max(1, reconcileConcurrentConsumers);
        factory.setPrefetchCount(Math.max(1, reconcilePrefetch));
        factory.setConcurrentConsumers(consumers);
        factory.setMaxConcurrentConsumers(Math.max(consumers, reconcileMaxConcurrentConsumers));
        // 消费失败直接 reject 进 DLQ（不无限 requeue），避免坏消息阻塞对账；消费端幂等，失败由对账兜底
        factory.setDefaultRequeueRejected(false);
        return factory;
    }

    // 店铺统计增量相关：请求只投递 MQ（削峰），消费端批量落库，失败进 DLQ 告警
    @Bean
    public Queue statIncQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", STAT_INC_DEAD_EXCHANGE);
        args.put("x-dead-letter-routing-key", STAT_INC_DEAD_ROUTING_KEY);
        return new Queue(STAT_INC_QUEUE, true, false, false, args);
    }

    @Bean
    public TopicExchange statIncExchange() {
        return new TopicExchange(STAT_INC_EXCHANGE);
    }

    @Bean
    public Binding statIncBinding(Queue statIncQueue, TopicExchange statIncExchange) {
        return BindingBuilder.bind(statIncQueue).to(statIncExchange).with(STAT_INC_ROUTING_KEY);
    }

    @Bean
    public Queue statIncDeadQueue() {
        return new Queue(STAT_INC_DEAD_QUEUE, true);
    }

    @Bean
    public DirectExchange statIncDeadExchange() {
        return new DirectExchange(STAT_INC_DEAD_EXCHANGE);
    }

    @Bean
    public Binding statIncDeadBinding(Queue statIncDeadQueue, DirectExchange statIncDeadExchange) {
        return BindingBuilder.bind(statIncDeadQueue).to(statIncDeadExchange).with(STAT_INC_DEAD_ROUTING_KEY);
    }

    /**
     * 店铺统计增量消费工厂（有限并发 + 限流）。
     *
     * <p>增量消息高频但不重：有限并发消化洪峰，prefetch 控制窗口；消费失败直接 reject
     * 进 DLQ 告警（不无限 requeue），避免单条坏消息阻塞后续增量。</p>
     */
    @Bean("statIncContainerFactory")
    public SimpleRabbitListenerContainerFactory statIncContainerFactory(
            ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        factory.setPrefetchCount(100);
        factory.setConcurrentConsumers(2);
        factory.setMaxConcurrentConsumers(4);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }

    /**
     * 店铺访问批量消费工厂。
     *
     * <p>削峰填谷：攒够 batchSize 条（或超过 receiveTimeout 时间）才投递给监听器，
     * 消费端一次性批量合并落库，避免每个访问请求直击大表。</p>
     */
    @Bean("visitBatchContainerFactory")
    public SimpleRabbitListenerContainerFactory visitBatchContainerFactory(
            ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        factory.setBatchListener(true);
        factory.setBatchSize(100);
        factory.setReceiveTimeout(5000L);
        factory.setPrefetchCount(300);
        factory.setConcurrentConsumers(2);
        factory.setMaxConcurrentConsumers(4);
        // 消费失败直接 reject 进 DLQ（不无限 requeue），避免坏消息阻塞批量消费；消费端幂等，丢失由对账兜底
        factory.setDefaultRequeueRejected(false);
        return factory;
    }

    @Bean
    public Queue attrSyncQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-message-ttl", 30 * 60 * 1000);
        args.put("x-dead-letter-exchange", ATTR_SYNC_DEAD_EXCHANGE);
        args.put("x-dead-letter-routing-key", ATTR_SYNC_DEAD_ROUTING_KEY);
        return new Queue(ATTR_SYNC_QUEUE, true, false, false, args);
    }

    @Bean
    public TopicExchange attrSyncExchange() {
        return new TopicExchange(ATTR_SYNC_EXCHANGE);
    }

    @Bean
    public Binding attrSyncBinding(Queue attrSyncQueue, TopicExchange attrSyncExchange) {
        return BindingBuilder.bind(attrSyncQueue).to(attrSyncExchange).with(ATTR_SYNC_ROUTING_KEY);
    }

    @Bean
    public Queue attrSyncDeadQueue() {
        return new Queue(ATTR_SYNC_DEAD_QUEUE, true);
    }

    @Bean
    public DirectExchange attrSyncDeadExchange() {
        return new DirectExchange(ATTR_SYNC_DEAD_EXCHANGE);
    }

    @Bean
    public Binding attrSyncDeadBinding(Queue attrSyncDeadQueue, DirectExchange attrSyncDeadExchange) {
        return BindingBuilder.bind(attrSyncDeadQueue).to(attrSyncDeadExchange).with(ATTR_SYNC_DEAD_ROUTING_KEY);
    }

    @Bean("attrSyncContainerFactory")
    public SimpleRabbitListenerContainerFactory attrSyncContainerFactory(
            ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        factory.setPrefetchCount(10);
        factory.setConcurrentConsumers(1);
        factory.setMaxConcurrentConsumers(2);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }

    /**
     * 配置JSON消息转换器，支持Java8时间类型
     */
    @Bean
    public MessageConverter jsonMessageConverter() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
