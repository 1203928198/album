package com.example.ht.product.change;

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

/** Dedicated business-event destination; never shares the ES/statistics subscription or checkpoint. */
@Component
@ConditionalOnProperty(prefix="product.change.canal", name="enabled", havingValue="true")
public class ProductChangeCanalClient implements SmartLifecycle {
    private static final Logger log = LoggerFactory.getLogger(ProductChangeCanalClient.class);
    private final ProductChangePublisher publisher;
    private final Supplier<CanalConnector> connectors;
    private final String schema;
    @Autowired private org.springframework.jdbc.core.JdbcTemplate db;
    private volatile boolean running;
    private volatile CanalConnector active;
    private Thread worker;

    @Autowired
    public ProductChangeCanalClient(ProductChangePublisher publisher,
            @Value("${product.change.canal.host:127.0.0.1}") String host,
            @Value("${product.change.canal.port:11114}") int port,
            @Value("${product.change.canal.destination:auto_transfer_changes}") String destination,
            @Value("${product.change.canal.schema:ht_db}") String schema,
            @Value("${product.change.canal.username:${canal.username:}}") String username,
            @Value("${product.change.canal.password:${canal.password:}}") String password) {
        this(publisher, () -> {
            SimpleCanalConnector connector = new SimpleCanalConnector(
                    new InetSocketAddress(host, port), username, password, destination);
            connector.setSoTimeout(10000);
            return connector;
        }, schema);
    }

    ProductChangeCanalClient(ProductChangePublisher publisher, Supplier<CanalConnector> connectors, String schema) {
        if (schema == null || !schema.matches("[A-Za-z0-9_]+")) throw new IllegalArgumentException("商品事件 Canal数据库名无效");
        this.publisher = publisher; this.connectors = connectors; this.schema = schema;
    }

    @Override public synchronized void start() {
        if (running) return;
        running = true;
        worker = new Thread(this::consume, "product-change-canal-client");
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
                connector.subscribe(schema + "\\.(sys_product|product_spec)");
                connector.rollback();
                log.info("[商品事件独立Canal] 已连接，订阅平台商品及规格，schema={}", schema);
                while (running) {
                    Message message = connector.getWithoutAck(500, 1L, TimeUnit.SECONDS);
                    if (message == null || message.getId() == -1) { Thread.sleep(200); continue; }
                    deliver(connector, message);
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception error) {
                if (running) log.error("[商品事件独立Canal] 采集或MQ投递失败，保留位点后重连", error);
            } finally {
                if (connector != null) try { connector.disconnect(); } catch (Exception error) { log.debug("商品事件 Canal连接关闭异常", error); }
                active = null;
            }
            if (running) try { Thread.sleep(1000); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); return; }
        }
    }

    void deliver(CanalConnector connector, Message message) {
        try {
            for (ProductChangeEvent event : ProductChangeDecoder.decode(message, schema)) {
                if (event.getShopId() == null) {
                    java.util.List<java.util.Map<String,Object>> rows = db.queryForList(
                            "SELECT create_user_id,source_list,name,description,main_image,main_image_doc_id FROM sys_product WHERE id=?", event.getProductId());
                    // A removed parent has its own delete event; a later spec cleanup is not a new product.
                    if (rows.isEmpty()) continue;
                    event.setShopId(((Number) rows.get(0).get("create_user_id")).longValue());
                    java.util.Map<String,Object> current = rows.get(0);
                    event.setSourceList((String) current.get("source_list"));
                    event.setName((String) current.get("name"));
                    event.setDescription((String) current.get("description"));
                    event.setMainImage((String) current.get("main_image"));
                    Object imageDocId = current.get("main_image_doc_id");
                    if (imageDocId != null) event.setMainImageDocId(((Number) imageDocId).longValue());
                }
                publisher.publish(event);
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
        if (connector != null) try { connector.disconnect(); } catch (Exception error) { log.debug("商品事件 Canal关闭异常", error); }
        if (worker != null && worker != Thread.currentThread()) {
            try { worker.join(15000); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            if (worker.isAlive()) log.error("商品事件 Canal线程尚未退出，关闭过程未完成");
        }
    }
    @Override public boolean isRunning() { return running; }
    @Override public int getPhase() { return Integer.MAX_VALUE - 50; }
}
