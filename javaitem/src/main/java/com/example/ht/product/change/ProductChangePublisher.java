package com.example.ht.product.change;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.*;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.stereotype.Component;
import java.util.concurrent.TimeUnit;

@Component
public class ProductChangePublisher {
    public static final String EXCHANGE = "automatic.transfer.change.exchange";
    public static final String QUEUE = "automatic.transfer.change.queue";
    private final RabbitTemplate template;
    public ProductChangePublisher(ConnectionFactory connectionFactory) {
        if (!(connectionFactory instanceof CachingConnectionFactory)) throw new IllegalStateException("商品事件要求MQ发布确认");
        CachingConnectionFactory cf = (CachingConnectionFactory) connectionFactory;
        cf.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.CORRELATED); cf.setPublisherReturns(true);
        template = new RabbitTemplate(cf); template.setMandatory(true); template.setMessageConverter(new Jackson2JsonMessageConverter());
    }
    @org.springframework.context.annotation.Bean
    public Declarables productChangeTopology() {
        DirectExchange exchange = new DirectExchange(EXCHANGE, true, false);
        Queue queue = QueueBuilder.durable(QUEUE).singleActiveConsumer().build();
        return new Declarables(exchange, queue, BindingBuilder.bind(queue).to(exchange).with("product.changed"));
    }
    public void publish(ProductChangeEvent event) {
        CorrelationData correlation = new CorrelationData(event.getEventId());
        template.convertAndSend(EXCHANGE, "product.changed", event, m -> {
            m.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            m.getMessageProperties().setMessageId(event.getEventId()); return m;
        }, correlation);
        try {
            CorrelationData.Confirm result = correlation.getFuture().get(10, TimeUnit.SECONDS);
            if (!result.isAck() || correlation.getReturned() != null) throw new IllegalStateException("商品事件未确认路由");
        } catch (InterruptedException error) { Thread.currentThread().interrupt(); throw new IllegalStateException("商品事件投递中断", error); }
        catch (Exception error) { throw new IllegalStateException("商品事件投递失败，保留Canal位点", error); }
    }
}
