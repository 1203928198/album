package com.example.ht.syncstats;

import com.alibaba.otter.canal.client.CanalConnector;
import com.alibaba.otter.canal.client.impl.SimpleCanalConnector;
import com.alibaba.otter.canal.protocol.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import java.net.InetSocketAddress;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** Independent connection and checkpoint; product Canal is never subscribed or acknowledged here. */
@Component
@ConditionalOnProperty(prefix="sync.stats.canal", name="enabled", havingValue="true")
public class AutoSyncCanalClient implements SmartLifecycle {
    private static final Logger log = LoggerFactory.getLogger(AutoSyncCanalClient.class);
    private final AutoSyncProjection projection;
    private final Supplier<CanalConnector> connectors;
    private final String schema;
    private volatile boolean running;
    private volatile CanalConnector active;
    private Thread worker;

    @Autowired
    public AutoSyncCanalClient(AutoSyncProjection projection,
            @Value("${sync.stats.canal.host:127.0.0.1}") String host,
            @Value("${sync.stats.canal.port:11114}") int port,
            @Value("${sync.stats.canal.destination:auto_sync_stats}") String destination,
            @Value("${sync.stats.canal.schema:ht_db}") String schema,
            @Value("${sync.stats.canal.username:${canal.username:}}") String username,
            @Value("${sync.stats.canal.password:${canal.password:}}") String password) {
        this(projection, () -> {
            SimpleCanalConnector connector = new SimpleCanalConnector(
                    new InetSocketAddress(host, port), username, password, destination);
            connector.setSoTimeout(10000);
            return connector;
        }, schema);
    }

    AutoSyncCanalClient(AutoSyncProjection projection, Supplier<CanalConnector> connectors, String schema) {
        if (schema == null || !schema.matches("[A-Za-z0-9_]+")) throw new IllegalArgumentException("自动转存 Canal数据库名无效");
        this.projection = projection; this.connectors = connectors; this.schema = schema;
    }

    @Override public synchronized void start() {
        if (running) return;
        running = true;
        worker = new Thread(this::consume, "auto-sync-canal-client");
        worker.setDaemon(true);
        worker.start();
    }

    private void consume() {
        while (running) {
            CanalConnector connector = null;
            try {
                connector = connectors.get(); active = connector;
                connector.connect();
                if (!running) break;
                connector.subscribe(schema + "\\.(shop_sync_item|shop_sync_rule|sys_user)");
                connector.rollback();
                log.info("[自动转存独立Canal] 已连接，订阅商品明细、规则及店铺三张表，schema={}", schema);
                while (running) {
                    Message message = connector.getWithoutAck(500, 1L, TimeUnit.SECONDS);
                    if (message == null || message.getId() == -1) { Thread.sleep(200); continue; }
                    deliver(connector, message);
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception error) {
                if (running) log.error("[自动转存独立Canal] 采集或ES写入失败，保留位点后重连", error);
            } finally {
                if (connector != null) try { connector.disconnect(); } catch (Exception error) { log.debug("自动转存 Canal连接关闭异常", error); }
                active = null;
            }
            if (running) try { Thread.sleep(1000); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); return; }
        }
    }

    void deliver(CanalConnector connector, Message message) {
        try {
            for (java.util.Map.Entry<String,java.util.Set<Long>> batch : AutoSyncCanalDecoder.decode(message, schema).entrySet()) {
                java.util.List<Long> ids = new java.util.ArrayList<>(batch.getValue());
                for (int start=0;start<ids.size();start+=500) projection.reconcile(batch.getKey(), ids.subList(start,Math.min(start+500,ids.size())));
            }
            connector.ack(message.getId());
        } catch (RuntimeException error) {
            try { connector.rollback(message.getId()); } catch (RuntimeException rollback) { error.addSuppressed(rollback); }
            throw error;
        }
    }

    @Override public synchronized void stop() {
        running = false;
        if (worker != null) worker.interrupt();
        CanalConnector connector = active;
        if (connector != null) try { connector.disconnect(); } catch (Exception error) { log.debug("自动转存 Canal关闭异常", error); }
        if (worker != null && worker != Thread.currentThread()) {
            try { worker.join(15000); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            if (worker.isAlive()) log.error("自动转存 Canal线程尚未退出，关闭过程未完成");
        }
    }
    @Override public boolean isRunning() { return running; }
    @Override public int getPhase() { return Integer.MAX_VALUE - 50; }
}
