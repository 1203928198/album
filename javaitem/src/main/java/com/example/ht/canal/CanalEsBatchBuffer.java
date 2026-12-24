package com.example.ht.canal;

import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductCategory;
import com.example.ht.product.mapper.ProductCategoryMapper;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.processor.ProductTransferProcessor;
import com.example.ht.product.service.ProductCategoryEsService;
import com.example.ht.product.service.ProductEsService;
import com.example.ht.productsync.service.ProductSyncRecordService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/** 一个Canal入口；搬家、转存独立消费，分类和来源缺失事件走通用队列。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CanalEsBatchBuffer {
    private static final int MAX_BATCH_SIZE = 500;
    private static final int FLUSH_INTERVAL_MS = 100;
    private static final int PRODUCT_GROUPS = 4;
    private static final int QUEUE_CAPACITY = 10000;
    private final ProductMapper productMapper;
    private final ProductCategoryMapper categoryMapper;
    private final ProductEsService productEsService;
    private final ProductCategoryEsService categoryEsService;
    private final CanalEsDeadLetterQueue deadLetterQueue;
    private final ProductTransferProcessor productTransferProcessor;
    private final ProductSyncRecordService productSyncRecordService;
    private final CanalEsSyncMetrics metrics;

    private static final class Lane {
        final String name;
        final BlockingQueue<CanalEsDeadLetterMessage> queue = new LinkedBlockingQueue<>(QUEUE_CAPACITY);
        final ScheduledExecutorService worker;
        final ExecutorService groupWorkers;
        volatile List<CanalEsDeadLetterMessage> inFlight;
        Lane(String name) {
            this.name = name;
            this.worker = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "Canal-Batch-" + name); t.setDaemon(true); return t;
            });
            java.util.concurrent.atomic.AtomicInteger threadNumber = new java.util.concurrent.atomic.AtomicInteger();
            this.groupWorkers = "common".equals(name) ? null : Executors.newFixedThreadPool(PRODUCT_GROUPS, r -> {
                Thread t = new Thread(r, "Canal-Group-" + name + "-" + threadNumber.incrementAndGet());
                t.setDaemon(true);return t;
            });
        }
    }
    private static final class Route {
        final Lane lane; int outstanding;
        Route(Lane lane) { this.lane = lane; }
    }
    private final Lane move = new Lane("move");
    private final Lane transfer = new Lane("transfer");
    private final Lane common = new Lane("common");
    // 仅保留已入队/正在执行的实体，完成后移除；来源变更或字段缺失时也不跨队列并行。
    private final ConcurrentHashMap<String, Route> routes = new ConcurrentHashMap<>();
    private final AtomicBoolean stopping = new AtomicBoolean();

    @PostConstruct public void init() {
        for (Lane lane : lanes()) {
            metrics.registerBatchLane(lane.name, lane.queue::size);
            lane.worker.scheduleWithFixedDelay(() -> flush(lane.name), FLUSH_INTERVAL_MS, FLUSH_INTERVAL_MS, TimeUnit.MILLISECONDS);
        }
    }
    public void submit(CanalEsOperation operation, Long id) { submit(operation, id, null); }
    public void submit(CanalEsOperation operation, Long id, Integer sourceType) {
        submit(CanalEsDeadLetterMessage.builder().operation(operation).id(id).sourceType(sourceType)
                .submittedAt(System.currentTimeMillis()).build());
    }
    public void submit(CanalEsDeadLetterMessage message) {
        if (message == null || message.getOperation() == null || message.getId() == null) throw new IllegalArgumentException("Canal事件缺少操作或ID");
        AtomicBoolean accepted = new AtomicBoolean();
        routes.compute(entityKey(message), (key, current) -> {
            Route route = current == null ? new Route(selectLane(message)) : current;
            if (!stopping.get() && route.lane.queue.offer(message)) { route.outstanding++; accepted.set(true); }
            return route.outstanding == 0 ? null : route;
        });
        if (!accepted.get()) {
            log.warn("[Canal] 队满或关闭中，事件转死信: operation={}, id={}, sourceType={}",message.getOperation(),message.getId(),message.getSourceType());
            deadLetterQueue.offer(message);
        }
    }
    private Lane selectLane(CanalEsDeadLetterMessage message) {
        if (!isProduct(message)) return common;
        Integer type = message.getSourceType();
        if (Integer.valueOf(1).equals(type)) return move;
        return type != null && type >= 2 && type <= 4 ? transfer : common;
    }
    private boolean isProduct(CanalEsDeadLetterMessage message) {
        return message.getOperation() == CanalEsOperation.PRODUCT_SYNC || message.getOperation() == CanalEsOperation.PRODUCT_DELETE;
    }
    private String entityKey(CanalEsDeadLetterMessage message) { return (isProduct(message) ? "p:" : "c:") + message.getId(); }
    private List<Lane> lanes() { return Arrays.asList(move, transfer, common); }
    private void release(CanalEsDeadLetterMessage message) {
        routes.computeIfPresent(entityKey(message),(key,route) -> --route.outstanding == 0 ? null : route);
    }
    private void flush(String name) {
        Lane lane = lanes().stream().filter(l -> l.name.equals(name)).findFirst().get();
        metrics.refreshBatchBufferSize(lanes().stream().mapToLong(l -> l.queue.size()).sum());
        // 每个lane仅由其工作线程调用；关闭时等待线程退出后再处理剩余队列。
        if (lane.inFlight == null) {
            List<CanalEsDeadLetterMessage> batch = new ArrayList<>(MAX_BATCH_SIZE);
            lane.queue.drainTo(batch, MAX_BATCH_SIZE);
            if (batch.isEmpty()) return;
            lane.inFlight = batch;
        }
        if (lane.groupWorkers == null) {
            try {
                process(lane, lane.inFlight, 0);
                lane.inFlight.forEach(this::release);
                lane.inFlight = null;
            } catch (Exception error) {
                log.error("[Canal] 批次未完成，保留本队列重试: lane={}, count={}",name,lane.inFlight.size(),error);
            }
        } else {
            processParallel(lane);
        }
        metrics.refreshBatchBufferSize(lanes().stream().mapToLong(l -> l.queue.size()).sum());
    }
    /** 固定四组，无单组条数限制；等待全部组结束后，调度线程才取下一批。 */
    private void processParallel(Lane lane) {
        List<List<CanalEsDeadLetterMessage>> groups = new ArrayList<>(PRODUCT_GROUPS);
        for (int i=0;i<PRODUCT_GROUPS;i++) groups.add(new ArrayList<>());
        for (CanalEsDeadLetterMessage event:lane.inFlight) {
            groups.get(Math.floorMod(Long.hashCode(event.getId()),PRODUCT_GROUPS)).add(event);
        }
        Map<Integer,Future<?>> futures=new LinkedHashMap<>();
        List<CanalEsDeadLetterMessage> remaining=new ArrayList<>();
        for(int i=0;i<groups.size();i++) {
            if(groups.get(i).isEmpty())continue;
            final int group=i;
            try {futures.put(group,lane.groupWorkers.submit(() -> process(lane,groups.get(group),group)));}
            catch(RejectedExecutionException error) {
                remaining.addAll(groups.get(group));
                log.error("[Canal] 分组未启动，保留重试: lane={}, group={}",lane.name,group,error);
            }
        }
        boolean interrupted=false;
        for(Map.Entry<Integer,Future<?>> entry:futures.entrySet()) {
            List<CanalEsDeadLetterMessage> events=groups.get(entry.getKey());
            // 即使关闭时被中断，也必须等运行组结束，才能释放路由/处理下一批。
            boolean finished=false;
            while(!finished) {
                try {entry.getValue().get();events.forEach(this::release);finished=true;}
                catch(InterruptedException error) {interrupted=true;}
                catch(ExecutionException | CancellationException error) {
                    remaining.addAll(events);finished=true;
                    log.error("[Canal] 分组未完成，仅保留该组重试: lane={}, group={}, count={}",lane.name,entry.getKey(),events.size(),error);
                }
            }
        }
        lane.inFlight=remaining.isEmpty()?null:remaining;
        if(interrupted)Thread.currentThread().interrupt();
    }
    private void process(Lane lane,List<CanalEsDeadLetterMessage> batch,int group) {
        Map<Boolean,List<CanalEsDeadLetterMessage>> groups=batch.stream().collect(Collectors.groupingBy(this::isProduct));
        for (Map.Entry<Boolean,List<CanalEsDeadLetterMessage>> entry : groups.entrySet()) {
            List<CanalEsDeadLetterMessage> events=entry.getValue();
            // 相同实体多个事件只回查一次当前数据库状态；过时DELETE不会删掉已恢复的记录。
            List<Long> ids=events.stream().map(CanalEsDeadLetterMessage::getId).distinct().collect(Collectors.toList());
            long oldest=events.stream().mapToLong(CanalEsDeadLetterMessage::getSubmittedAt).min().orElse(System.currentTimeMillis());
            int attempts = events.stream().anyMatch(CanalEsDeadLetterMessage::isRetryDelivery) ? 3 : 1;
            for (int attempt = 1; attempt <= attempts; attempt++) {
                long started=System.nanoTime();
                long dbNs=0,mappingNs=0,esNs=0,recordsNs=0;
                boolean success=false;
                String operation=entry.getKey()?"PRODUCT_RECONCILE":"CATEGORY_RECONCILE";
                try {
                    if (entry.getKey()) {
                        List<Product> products=productMapper.selectBatchIds(ids);
                        dbNs=System.nanoTime()-started;
                        Set<Long> alive=products.stream().map(Product::getId).collect(Collectors.toSet());
                        List<Long> removed=ids.stream().filter(id -> !alive.contains(id)).collect(Collectors.toList());
                        long stage=System.nanoTime();
                        products.forEach(productTransferProcessor::syncSourceUserMappingIfTransferred);
                        mappingNs=System.nanoTime()-stage;stage=System.nanoTime();
                        if(!products.isEmpty()) productEsService.syncProducts(products);
                        if(!removed.isEmpty()) productEsService.deleteProducts(removed);
                        esNs=System.nanoTime()-stage;stage=System.nanoTime();
                        if(!products.isEmpty()) productSyncRecordService.recordProductSyncBatchSuccess(products);
                        if(!removed.isEmpty()) productSyncRecordService.recordProductRemoveBatchSuccess(removed);
                        recordsNs=System.nanoTime()-stage;
                    } else {
                        List<ProductCategory> categories=categoryMapper.selectBatchIds(ids);
                        dbNs=System.nanoTime()-started;
                        Set<Long> alive=categories.stream().map(ProductCategory::getId).collect(Collectors.toSet());
                        List<Long> removed=ids.stream().filter(id -> !alive.contains(id)).collect(Collectors.toList());
                        long stage=System.nanoTime();
                        if(!categories.isEmpty()) categoryEsService.syncCategories(categories);
                        if(!removed.isEmpty()) categoryEsService.deleteCategories(removed);
                        esNs=System.nanoTime()-stage;
                    }
                    success=true;
                    metrics.recordBatchSuccess(events.size(),System.currentTimeMillis()-oldest);
                    break;
                } catch(Exception error) {
                    if (attempt < attempts) {
                        log.warn("[Canal] 本队列死信补偿失败，稍后再次尝试: lane={}, attempt={}",lane.name,attempt,error);
                        try {Thread.sleep(500L * attempt);} catch(InterruptedException interrupted) {Thread.currentThread().interrupt();}
                        continue;
                    }
                    metrics.recordBatchFailure(operation,events.size(),errorText(error));
                    Map<CanalEsOperation,List<CanalEsDeadLetterMessage>> failures = events.stream()
                            .collect(Collectors.groupingBy(CanalEsDeadLetterMessage::getOperation));
                    failures.forEach((op,failedEvents) -> productSyncRecordService.recordProductSyncBatchFailed(op,
                            failedEvents.stream().map(CanalEsDeadLetterMessage::getId).collect(Collectors.toList()),
                            "BATCH_FAILED",errorText(error)));
                    for(CanalEsDeadLetterMessage event:events) {
                        CanalEsDeadLetterMessage failed = event.toBuilder().lastError(errorText(error))
                                .lastErrorTime(System.currentTimeMillis())
                                .retryCount(event.getRetryCount() + (event.isRetryDelivery() ? 1 : 0)).build();
                        deadLetterQueue.offer(failed);
                    }
                } finally {
                    long elapsed=System.nanoTime()-started;
                    metrics.recordLaneBatch(lane.name,success,events.size(),System.currentTimeMillis()-oldest,elapsed);
                    log.info("[Canal批次] lane={}, group={}, operation={}, events={}, uniqueIds={}, queued={}, success={}, elapsedMs={}, dbReadMs={}, sourceMappingMs={}, esMs={}, recordsMs={}",
                            lane.name,group,operation,events.size(),ids.size(),lane.queue.size(),success,elapsed/1000000,dbNs/1000000,mappingNs/1000000,esNs/1000000,recordsNs/1000000);
                }
            }
        }
    }
    @PreDestroy public void shutdown() {
        stopping.set(true);
        for(Lane lane:lanes()) lane.worker.shutdown();
        for(Lane lane:lanes()) {
            try {
                boolean terminated=lane.worker.awaitTermination(30,TimeUnit.SECONDS);
                if(!terminated) lane.worker.shutdownNow();
                if(lane.groupWorkers!=null) lane.groupWorkers.shutdown();
                // 超时中的批次额外留一份死信，正常退出时排空所有等待事件；重复消费按最新状态收敛。
                List<CanalEsDeadLetterMessage> active=lane.inFlight;
                if(active!=null) {
                    for(CanalEsDeadLetterMessage m:active) {deadLetterQueue.offer(m);if(terminated)release(m);}
                    if(terminated)lane.inFlight=null;
                }
                CanalEsDeadLetterMessage m;while((m=lane.queue.poll())!=null){deadLetterQueue.offer(m);release(m);}
            } catch(InterruptedException error) {Thread.currentThread().interrupt();lane.worker.shutdownNow();if(lane.groupWorkers!=null)lane.groupWorkers.shutdown();}
        }
    }
    private String errorText(Exception error) {String text=error.getMessage()==null?error.getClass().getSimpleName():error.getMessage();return text.length()>500?text.substring(0,500):text;}
}
