package com.example.ht.ocres;

import com.example.ht.ocrstats.OcrTaskEsClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.*;
import org.slf4j.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.context.SmartLifecycle;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.CancellationException;

/** Six independent batch coordinators, each with two processing threads and one DLQ thread. */
@Component
@ConditionalOnExpression("${ocr.stats.canal.enabled:false} or ${feature.canal.enabled:false}")
public class OcrTaskEsWorkers implements SmartLifecycle {
    private static final Logger log=LoggerFactory.getLogger(OcrTaskEsWorkers.class);
    private final ConnectionFactory factory;private final OcrTaskSynchronizer sync;private final OcrTaskPublisher publisher;private final OcrTaskEsClient es;
    @org.springframework.beans.factory.annotation.Autowired
    private OcrSyncFailureStore failureStore;
    private final ObjectMapper json=new ObjectMapper();
    private final List<ExecutorService> executors=new ArrayList<>();
    private final Set<org.springframework.amqp.rabbit.connection.Connection> connections=ConcurrentHashMap.newKeySet();
    private final Set<Channel> channels=ConcurrentHashMap.newKeySet();
    private volatile boolean running;
    public OcrTaskEsWorkers(ConnectionFactory factory,OcrTaskSynchronizer sync,OcrTaskPublisher publisher,OcrTaskEsClient es){this.factory=factory;this.sync=sync;this.publisher=publisher;this.es=es;}
    @Override public synchronized void start(){
        if(running)return;running=true;
    }
    /** 等容器就绪再连 ES/MQ，避免启动失败关 RestClient 时消费线程打出 Request execution cancelled。 */
    @EventListener(ApplicationReadyEvent.class)
    public synchronized void onApplicationReady(){
        if(!running||!executors.isEmpty())return;
        for(String type:OcrTaskQueues.TYPES){
            ExecutorService groups=Executors.newFixedThreadPool(2,r->thread(r,"ocr-es-"+type+"-processor"));executors.add(groups);
            ExecutorService normal=Executors.newSingleThreadExecutor(r->thread(r,"ocr-es-"+type+"-batch"));executors.add(normal);normal.submit(()->consume(type,false,groups));
            ExecutorService dead=Executors.newSingleThreadExecutor(r->thread(r,"ocr-es-"+type+"-dead"));executors.add(dead);dead.submit(()->consume(type,true,null));
        }
    }
    private Thread thread(Runnable r,String name){Thread t=new Thread(r,name);t.setDaemon(true);return t;}
    private void consume(String type,boolean dead,ExecutorService groups){
        String queue=dead?OcrTaskQueues.dead(type):OcrTaskQueues.normal(type);
        while(running&&!Thread.currentThread().isInterrupted()){
            org.springframework.amqp.rabbit.connection.Connection connection=null;Channel channel=null;
            try {
                es.ensureIndex();connection=factory.createConnection();connections.add(connection);channel=connection.createChannel(false);channels.add(channel);
                OcrTaskPublisher.declare(channel);channel.basicQos(500);
                BlockingQueue<Delivery> deliveries=new LinkedBlockingQueue<>();
                java.util.concurrent.atomic.AtomicBoolean cancelled=new java.util.concurrent.atomic.AtomicBoolean();
                channel.basicConsume(queue,false,(tag,delivery)->deliveries.add(delivery),tag->cancelled.set(true));
                while(running&&channel.isOpen()&&!cancelled.get()){
                    List<Delivery> batch=OcrTaskBatcher.collect(deliveries,500,100);if(batch.isEmpty())continue;
                    Map<Delivery,OcrTaskPublisher.Event> decoded=new LinkedHashMap<>();List<Delivery> invalid=new ArrayList<>();
                    for(Delivery delivery:batch){try{OcrTaskPublisher.Event event=json.readValue(delivery.getBody(),OcrTaskPublisher.Event.class);if(event.id<=0||!type.equals(event.type))throw new IllegalArgumentException("OCR消息类型或ID错误");decoded.put(delivery,event);}catch(Exception error){invalid.add(delivery);log.error("OCR同步消息无法解析: queue={}, deliveryTag={}",queue,delivery.getEnvelope().getDeliveryTag(),error);}}
                    Set<Long> failed=new HashSet<>();List<OcrTaskPublisher.Event> events=new ArrayList<>(decoded.values());
                    long started=System.nanoTime();
                    if(dead){failed.addAll(reconcile(events));}
                    else {
                        List<Future<Set<Long>>> results=new ArrayList<>();
                        for(List<OcrTaskPublisher.Event> group:OcrTaskBatcher.partition(events,2,e->e.id))if(!group.isEmpty())results.add(groups.submit(()->reconcile(group)));
                        for(Future<Set<Long>> result:results)failed.addAll(result.get());
                    }
                    complete(events,failed,dead);
                    for(Map.Entry<Delivery,OcrTaskPublisher.Event> entry:decoded.entrySet())
                        channel.basicAck(entry.getKey().getEnvelope().getDeliveryTag(),false);
                    for(Delivery delivery:invalid)channel.basicNack(delivery.getEnvelope().getDeliveryTag(),false,dead);
                    log.info("[OCR ES批次] type={}, dead={}, count={}, failed={}, elapsedMs={}",type,dead,batch.size(),failed.size()+invalid.size(),TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-started));
                    if(dead&&(!failed.isEmpty()||!invalid.isEmpty()))Thread.sleep(1000);
                }
            }catch(InterruptedException interrupted){Thread.currentThread().interrupt();}
            catch(Exception error){
                if(!running)return;
                if(isEsCancelled(error)){
                    log.warn("OCR ES客户端尚未就绪或正在关闭，稍后重试: queue={}",queue);
                    try{Thread.sleep(3000);}catch(InterruptedException e){Thread.currentThread().interrupt();return;}
                }else{
                    log.error("OCR ES消费失败，未确认消息由MQ保留: queue={}",queue,error);
                    try{Thread.sleep(1000);}catch(InterruptedException e){Thread.currentThread().interrupt();}
                }
            }
            finally{
                if(channel!=null){channels.remove(channel);closeChannel(channel);}
                if(connection!=null){connections.remove(connection);connection.close();}
            }
        }
    }
    void complete(List<OcrTaskPublisher.Event> events,Set<Long> failed,boolean dead){
                    List<OcrTaskPublisher.Event> retry=new ArrayList<>();
                    for(OcrTaskPublisher.Event event:events) {
                        if(!failed.contains(event.id)) continue;
                        if(dead && event.retryCount>=5) {
                            failureStore.record(event.id,event.type);
                        } else {
                            OcrTaskPublisher.Event next=new OcrTaskPublisher.Event(event.id,event.type);
                            next.retryCount=dead?event.retryCount+1:1;
                            retry.add(next);
                        }
                    }
                    // Persist final failures / confirm retry publication before acknowledging deliveries.
                    if(!retry.isEmpty())publisher.publish(retry,true);
    }
    private Set<Long> reconcile(List<OcrTaskPublisher.Event> events){
        Set<Long> ids=new LinkedHashSet<>();for(OcrTaskPublisher.Event e:events)ids.add(e.id);if(ids.isEmpty())return Collections.emptySet();
        try{return sync.reconcile(ids);}catch(Exception error){log.error("OCR ES批量同步失败，保留全部失败任务: count={}",ids.size(),error);return ids;}
    }
    private static boolean isEsCancelled(Throwable error){
        for(Throwable t=error;t!=null;t=t.getCause()){
            if(t instanceof CancellationException)return true;
            if(t instanceof RuntimeException && "Request execution cancelled".equals(t.getMessage()))return true;
        }
        return false;
    }
    private void closeChannel(Channel channel){
        try{org.springframework.amqp.rabbit.connection.RabbitUtils.setPhysicalCloseRequired(channel,true);channel.close();}catch(Exception ignored){}
    }
    @Override public synchronized void stop(){running=false;for(Channel channel:channels)closeChannel(channel);for(ExecutorService executor:executors)executor.shutdownNow();for(org.springframework.amqp.rabbit.connection.Connection connection:connections)connection.close();}
    @Override public boolean isRunning(){return running;}
    @Override public int getPhase(){return Integer.MAX_VALUE-100;}
}
