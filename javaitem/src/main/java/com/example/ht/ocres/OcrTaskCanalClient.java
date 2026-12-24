package com.example.ht.ocres;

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
@ConditionalOnProperty(prefix="ocr.stats.canal", name="enabled", havingValue="true")
public class OcrTaskCanalClient implements SmartLifecycle {
    private static final Logger log = LoggerFactory.getLogger(OcrTaskCanalClient.class);
    private final OcrTaskPublisher publisher;
    private final Supplier<CanalConnector> connectors;
    private final String schema;
    private volatile boolean running;
    private volatile CanalConnector active;
    private Thread worker;

    @Autowired
    public OcrTaskCanalClient(OcrTaskPublisher publisher,
            @Value("${ocr.stats.canal.host:127.0.0.1}") String host,
            @Value("${ocr.stats.canal.port:11113}") int port,
            @Value("${ocr.stats.canal.destination:ocr_stats}") String destination,
            @Value("${ocr.stats.canal.schema:ht_db}") String schema,
            @Value("${ocr.stats.canal.username:${canal.username:}}") String username,
            @Value("${ocr.stats.canal.password:${canal.password:}}") String password) {
        this(publisher, () -> {
            SimpleCanalConnector connector = new SimpleCanalConnector(
                    new InetSocketAddress(host, port), username, password, destination);
            connector.setSoTimeout(10000);
            return connector;
        }, schema);
    }

    OcrTaskCanalClient(OcrTaskPublisher publisher, Supplier<CanalConnector> connectors, String schema) {
        if (schema == null || !schema.matches("[A-Za-z0-9_]+")) throw new IllegalArgumentException("OCR Canal数据库名无效");
        this.publisher = publisher; this.connectors = connectors; this.schema = schema;
    }

    @Override public synchronized void start() {
        if (running) return;
        running = true;
        worker = new Thread(this::consume, "ocr-task-canal-client");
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
                connector.subscribe(schema + "\\.ocr_task");
                connector.rollback();
                log.info("[OCR独立Canal] 已连接，订阅={}.ocr_task", schema);
                while (running) {
                    Message message = connector.getWithoutAck(500, 1L, TimeUnit.SECONDS);
                    if (message == null || message.getId() == -1) { Thread.sleep(200); continue; }
                    deliver(connector, message);
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception error) {
                if (running) log.error("[OCR独立Canal] 采集或MQ投递失败，保留位点后重连", error);
            } finally {
                if (connector != null) try { connector.disconnect(); } catch (Exception error) { log.debug("OCR Canal连接关闭异常", error); }
                active = null;
            }
            if (running) try { Thread.sleep(1000); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); return; }
        }
    }

    void deliver(CanalConnector connector, Message message) {
        try {
            publisher.publish(OcrTaskCanalDecoder.decode(message, schema), false);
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
        if (connector != null) try { connector.disconnect(); } catch (Exception error) { log.debug("OCR Canal关闭异常", error); }
        if (worker != null && worker != Thread.currentThread()) {
            try { worker.join(15000); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            if (worker.isAlive()) log.error("OCR Canal线程尚未退出，关闭过程未完成");
        }
    }
    @Override public boolean isRunning() { return running; }
    @Override public int getPhase() { return Integer.MAX_VALUE - 50; }
}
