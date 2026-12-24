package com.example.ht.monitor;

import org.springframework.boot.actuate.health.*;
import org.springframework.stereotype.Service;
import javax.annotation.PreDestroy;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

/** 有界并发探测，返回状态和耗时，不暴露连接信息、异常详情或密码。 */
@Service
public class AdminServiceHealthService {
    private final HealthContributorRegistry registry;
    private final ExecutorService executor = new ThreadPoolExecutor(3, 3, 0, TimeUnit.SECONDS,
            new SynchronousQueue<>(), runnable -> { Thread t = new Thread(runnable, "admin-health-probe"); t.setDaemon(true); return t; },
            new ThreadPoolExecutor.AbortPolicy());
    private Map<String,Object> cached;
    private long expiresAt;
    public AdminServiceHealthService(HealthContributorRegistry registry) { this.registry = registry; }

    public synchronized Map<String,Object> check() {
        if (cached != null && System.currentTimeMillis() < expiresAt) return cached;
        String[][] services = {{"database", "数据库", "db"}, {"redis", "Redis", "redis"}, {"rabbitmq", "RabbitMQ", "rabbit"}};
        List<Map<String,Object>> rows = new ArrayList<>();
        List<Future<Map<String,Object>>> tasks = new ArrayList<>();
        long started = System.nanoTime();
        for (String[] service : services) {
            Map<String,Object> row = new LinkedHashMap<>();
            row.put("key", service[0]); row.put("name", service[1]); rows.add(row);
            HealthContributor contributor = registry.getContributor(service[2]);
            if (contributor == null) { row.put("status", "NOT_CONFIGURED"); tasks.add(null); continue; }
            try { tasks.add(executor.submit(() -> {
                long probeStarted = System.nanoTime();
                Map<String,Object> probe = new LinkedHashMap<>();
                probe.put("status", status(contributor));
                probe.put("elapsedMs", TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-probeStarted));
                return probe;
            })); }
            catch (RejectedExecutionException e) { row.put("status", "BUSY"); tasks.add(null); }
        }
        long deadline = started + TimeUnit.SECONDS.toNanos(3);
        for (int i=0; i<tasks.size(); i++) {
            Future<Map<String,Object>> task = tasks.get(i); Map<String,Object> row = rows.get(i);
            if (task != null) {
                try { row.putAll(task.get(Math.max(1, deadline-System.nanoTime()), TimeUnit.NANOSECONDS)); }
                catch (TimeoutException e) { row.put("status", "TIMEOUT"); task.cancel(true); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); row.put("status", "UNKNOWN"); task.cancel(true); }
                catch (Exception e) { row.put("status", "DOWN"); }
            }
            if (!row.containsKey("elapsedMs")) row.put("elapsedMs", task == null ? 0 : TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-started));
        }
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("checkedAt", Instant.now().toString()); result.put("services", rows);
        cached = result; expiresAt = System.currentTimeMillis()+10000;
        return result;
    }

    private String status(HealthContributor contributor) {
        if (contributor instanceof HealthIndicator) return ((HealthIndicator) contributor).health().getStatus().getCode();
        if (contributor instanceof CompositeHealthContributor) {
            boolean any=false; String combined="UP";
            for (NamedContributor<HealthContributor> child : (CompositeHealthContributor) contributor) {
                any=true; String state=status(child.getContributor());
                if ("DOWN".equals(state) || "OUT_OF_SERVICE".equals(state)) return state;
                if (!"UP".equals(state)) combined="UNKNOWN";
            }
            return any ? combined : "UNKNOWN";
        }
        return "UNKNOWN";
    }
    @PreDestroy public void close() { executor.shutdownNow(); }
}
