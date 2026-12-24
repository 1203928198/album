package com.example.ht.ocres;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.*;
import org.springframework.amqp.rabbit.connection.AbstractConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.stereotype.Component;
import javax.annotation.PreDestroy;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** A dedicated confirm channel: Canal may acknowledge only after durable MQ acceptance. */
@Component
public class OcrTaskPublisher {
    public static final class Event {
        public long id; public String type; public int retryCount;
        public Event() {}
        public Event(long id,String type){if(id<=0)throw new IllegalArgumentException("Invalid OCR task ID");OcrTaskQueues.check(type);this.id=id;this.type=type;}
    }
    private final ConnectionFactory factory;
    private final ObjectMapper json=new ObjectMapper();
    private final AtomicBoolean returned=new AtomicBoolean();
    private com.rabbitmq.client.Connection connection;
    private Channel channel;
    public OcrTaskPublisher(ConnectionFactory factory){this.factory=factory;}
    private Channel channel() throws Exception {
        if(channel!=null&&channel.isOpen())return channel;
        close();
        if(!(factory instanceof AbstractConnectionFactory))throw new IllegalStateException("OCR同步需要Rabbit原生连接工厂");
        connection=((AbstractConnectionFactory)factory).getRabbitConnectionFactory().newConnection("ocr-task-es-publisher");
        channel=connection.createChannel();channel.confirmSelect();
        channel.addReturnListener((replyCode,replyText,exchange,routingKey,properties,body)->returned.set(true));
        declare(channel);return channel;
    }
    public static void declare(Channel channel) throws java.io.IOException {
        channel.exchangeDeclare(OcrTaskQueues.EXCHANGE,"direct",true);
        channel.exchangeDeclare(OcrTaskQueues.DEAD_EXCHANGE,"direct",true);
        for(String type:OcrTaskQueues.TYPES){
            Map<String,Object> args=new HashMap<>();args.put("x-dead-letter-exchange",OcrTaskQueues.DEAD_EXCHANGE);args.put("x-dead-letter-routing-key",type);
            channel.queueDeclare(OcrTaskQueues.normal(type),true,false,false,args);
            channel.queueDeclare(OcrTaskQueues.dead(type),true,false,false,null);
            channel.queueBind(OcrTaskQueues.normal(type),OcrTaskQueues.EXCHANGE,type);
            channel.queueBind(OcrTaskQueues.dead(type),OcrTaskQueues.DEAD_EXCHANGE,type);
        }
    }
    public synchronized void publish(Collection<Event> events,boolean dead) {
        if(events.isEmpty())return;
        try {
            Channel ch=channel();returned.set(false);
            for(Event event:events){OcrTaskQueues.check(event.type);if(event.id<=0)throw new IllegalArgumentException("Invalid OCR task ID");
                ch.basicPublish(dead?OcrTaskQueues.DEAD_EXCHANGE:OcrTaskQueues.EXCHANGE,event.type,true,
                        new AMQP.BasicProperties.Builder().deliveryMode(2).contentType("application/json").build(),json.writeValueAsBytes(event));
            }
            ch.waitForConfirmsOrDie(5000);
            if(returned.get())throw new IllegalStateException("OCR同步消息未路由到持久队列");
        }catch(Exception error){close();throw new IllegalStateException("OCR同步消息投递未确认，保留源消息重试",error);}
    }
    @PreDestroy public synchronized void close(){
        try{if(channel!=null)channel.close();}catch(Exception ignored){}finally{channel=null;}
        try{if(connection!=null)connection.close();}catch(Exception ignored){}finally{connection=null;}
    }
}
