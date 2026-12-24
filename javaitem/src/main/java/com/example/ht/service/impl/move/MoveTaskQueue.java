package com.example.ht.service.impl.move;

import com.example.ht.newdata.dto.MoveTaskQueueConfigVO;
import com.example.ht.newdata.service.SystemConfigService;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 全局搬家任务队列管理器
 * - 所有一键搬家请求统一进入全局队列
 * - 配置三项参数：最大并行任务数、每批商品数量、批次休眠时长
 * - 默认只允许1个任务同时运行，其余任务排队
 * - 支持任务取消、排队查询
 */
@Slf4j
@Component
public class MoveTaskQueue {

    @Autowired
    private SystemConfigService systemConfigService;

    // ==================== 可配置参数 ====================
    /** 最大并行任务数，默认1 */
    private volatile int maxParallelTasks = 1;
    /** 每批商品数量，默认100 */
    private volatile int batchSize = 100;
    /** 批次间休眠时长（毫秒），默认500ms */
    private volatile long batchSleepMs = 500;

    // ==================== 队列状态 ====================
    /** 排队队列 */
    private final LinkedList<MoveTask> waitingQueue = new LinkedList<>();
    /** 正在执行的任务 */
    private final Map<String, MoveTask> runningTasks = new ConcurrentHashMap<>();
    /** 队列锁 */
    private final ReentrantLock queueLock = new ReentrantLock();
    /** 信号量：控制并行数 */
    /** 任务ID自增 */
    private final AtomicInteger taskIdSeq = new AtomicInteger(0);

    /** 线程池：执行搬家任务 */
    private final ExecutorService executor = new ThreadPoolExecutor(
            4, 8, 60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(500),
            new ThreadFactory() {
                private final AtomicInteger counter = new AtomicInteger(0);
                @Override
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "move-task-" + counter.incrementAndGet());
                    t.setDaemon(true);
                    return t;
                }
            },
            new ThreadPoolExecutor.CallerRunsPolicy()
    );

    @PostConstruct
    public void initSystemConfig() {
        refreshConfigFromSystemConfig();
    }

    // ==================== 配置方法 ====================

    public synchronized void refreshConfigFromSystemConfig() {
        MoveTaskQueueConfigVO config = systemConfigService.getMoveTaskQueueConfig();
        setMaxParallelTasks(config.getMaxParallelTasks());
        setBatchSize(config.getBatchSize());
        setBatchSleepMs(config.getBatchSleepMs());
        log.info("[搬家队列] 已加载系统配置, maxParallelTasks={}, batchSize={}, batchSleepMs={}",
                maxParallelTasks, batchSize, batchSleepMs);
        scheduleNext();
    }

    public synchronized void setMaxParallelTasks(int max) {
        this.maxParallelTasks = Math.max(1, max);
    }

    public synchronized void setBatchSize(int size) {
        this.batchSize = Math.max(10, size);
    }

    public synchronized void setBatchSleepMs(long ms) {
        this.batchSleepMs = Math.max(0, ms);
    }

    public int getMaxParallelTasks() { return maxParallelTasks; }
    public int getBatchSize() { return batchSize; }
    public long getBatchSleepMs() { return batchSleepMs; }

    // ==================== 任务提交 ====================

    /**
     * 提交搬家任务到队列
     * @param taskKey 任务唯一标识（userId::resourceUrl）
     * @param runnable 任务执行逻辑
     * @return MoveTask 包含排队位置等信息
     */
    public MoveTask submit(String taskKey, Runnable runnable) {
        return submit(taskKey, runnable, 0);
    }

    /**
     * 提交搬家任务到队列
     * @param taskKey 任务唯一标识（userId::resourceUrl）
     * @param runnable 任务执行逻辑
     * @param estimatedProductCount 预估商品数量，用于计算排队等待时间；0表示未知
     * @return MoveTask 包含排队位置等信息
     */
    public MoveTask submit(String taskKey, Runnable runnable, int estimatedProductCount) {
        queueLock.lock();
        try {
            // 检查是否已在队列或运行中
            if (runningTasks.containsKey(taskKey)) {
                return null; // 已在运行
            }
            for (MoveTask t : waitingQueue) {
                if (t.getTaskKey().equals(taskKey)) {
                    return null; // 已在排队
                }
            }

            MoveTask task = new MoveTask();
            task.setTaskId(taskIdSeq.incrementAndGet());
            task.setTaskKey(taskKey);
            task.setSubmitTime(System.currentTimeMillis());
            task.setStatus("waiting");
            task.setRunnable(runnable);
            task.setEstimatedProductCount(estimatedProductCount);

            waitingQueue.add(task);
            updateQueuePositions();
            log.info("[搬家队列] 任务入队, taskKey={}, 预估商品数={}, 队列长度={}", taskKey, estimatedProductCount, waitingQueue.size());

            // 尝试调度
            scheduleNext();

            return task;
        } finally {
            queueLock.unlock();
        }
    }

    /**
     * 调度下一个等待中的任务
     */
    private void scheduleNext() {
        queueLock.lock();
        try {
            // 计算有效运行数（排除已取消但线程尚未退出的任务）
            int effectiveRunning = 0;
            for (MoveTask t : runningTasks.values()) {
                if (!t.isCancelled()) effectiveRunning++;
            }
            while (!waitingQueue.isEmpty() && effectiveRunning < maxParallelTasks) {
                MoveTask task = waitingQueue.pollFirst();
                if (task == null) break;

                task.setStatus("running");
                task.setStartTime(System.currentTimeMillis());
                runningTasks.put(task.getTaskKey(), task);
                effectiveRunning++;

                // 更新排队位置
                updateQueuePositions();

                final MoveTask finalTask = task;
                Future<?> future = executor.submit(() -> {
                    try {
                        finalTask.setExecutingThread(Thread.currentThread());
                        log.info("[搬家队列] 任务开始执行, taskKey={}", finalTask.getTaskKey());
                        finalTask.getRunnable().run();
                    } catch (Exception e) {
                        log.error("[搬家队列] 任务执行异常, taskKey={}", finalTask.getTaskKey(), e);
                    } finally {
                        finalTask.setExecutingThread(null);
                        completeTask(finalTask);
                    }
                });
                finalTask.setFuture(future);
            }
        } finally {
            queueLock.unlock();
        }
    }

    private void completeTask(MoveTask task) {
        queueLock.lock();
        try {
            runningTasks.remove(task.getTaskKey());
            task.setStatus(task.isCancelled() ? "cancelled" : "completed");
            task.setEndTime(System.currentTimeMillis());
            task.setFuture(null);
            log.info("[搬家队列] 任务结束, taskKey={}, status={}, 耗时={}ms",
                    task.getTaskKey(), task.getStatus(), task.getEndTime() - task.getSubmitTime());

            // 自动调度队列中下一个任务
            scheduleNext();
        } finally {
            queueLock.unlock();
        }
    }

    private void updateQueuePositions() {
        int pos = 0;
        for (MoveTask task : waitingQueue) {
            task.setQueuePosition(pos++);
        }
    }

    // ==================== 查询方法 ====================

    /** 每件商品预估耗时（秒），包含解析+文档创建+入库 */
    private static final double SECONDS_PER_PRODUCT = 0.5;
    /** 商品数未知时的默认预估耗时（秒） */
    private static final long DEFAULT_TASK_SECONDS = 300L;
    /** 最小预估耗时（秒），即使只有1件商品也需要解析等开销 */
    private static final long MIN_TASK_SECONDS = 30L;

    /**
     * 根据商品数量计算单个任务的预估耗时（秒）
     */
    private long estimateTaskSeconds(MoveTask task) {
        int count = task.getEstimatedProductCount();
        if (count <= 0) {
            return DEFAULT_TASK_SECONDS;
        }
        return Math.max(MIN_TASK_SECONDS, (long) (count * SECONDS_PER_PRODUCT));
    }

    /**
     * 查询任务状态（排队位置、剩余时间）
     */
    public MoveTaskStatus getTaskStatus(String taskKey) {
        queueLock.lock();
        try {
            // 检查运行中（已取消的任务视为不存在，等待执行线程退出后 completeTask 自然移除）
            MoveTask running = runningTasks.get(taskKey);
            if (running != null && !running.isCancelled()) {
                MoveTaskStatus status = new MoveTaskStatus();
                status.setTaskKey(taskKey);
                status.setStatus("running");
                status.setQueuePosition(0);
                // 运行中的任务：根据已执行时间和预估总耗时计算剩余时间
                long estimatedTotal = estimateTaskSeconds(running);
                long elapsed = (System.currentTimeMillis() - running.getStartTime()) / 1000;
                long remaining = Math.max(0, estimatedTotal - elapsed);
                status.setEstimatedWaitSeconds(remaining);
                return status;
            }

            // 检查排队中：累加前面所有任务（含正在运行的任务）的预估耗时
            long waitSeconds = 0;
            // 加上当前运行中任务的剩余时间
            for (MoveTask rt : runningTasks.values()) {
                long estTotal = estimateTaskSeconds(rt);
                long elapsed = (System.currentTimeMillis() - rt.getStartTime()) / 1000;
                waitSeconds += Math.max(0, estTotal - elapsed);
            }

            int pos = 0;
            for (MoveTask task : waitingQueue) {
                if (task.getTaskKey().equals(taskKey)) {
                    MoveTaskStatus s = new MoveTaskStatus();
                    s.setTaskKey(taskKey);
                    s.setStatus("waiting");
                    s.setQueuePosition(pos);
                    s.setEstimatedWaitSeconds(waitSeconds);
                    return s;
                }
                // 累加前面排队任务的预估耗时
                waitSeconds += estimateTaskSeconds(task);
                pos++;
            }

            // 不在队列中
            return null;
        } finally {
            queueLock.unlock();
        }
    }

    /**
     * 取消任务（排队中的直接移除，运行中的设置取消标志）
     */
    public boolean cancelTask(String taskKey) {
        queueLock.lock();
        try {
            // 1. 排队中的任务直接移除
            Iterator<MoveTask> it = waitingQueue.iterator();
            while (it.hasNext()) {
                MoveTask task = it.next();
                if (task.getTaskKey().equals(taskKey)) {
                    it.remove();
                    task.setCancelled(true);
                    task.setStatus("cancelled");
                    updateQueuePositions();
                    log.info("[搬家队列] 排队任务已取消, taskKey={}", taskKey);
                    return true;
                }
            }

            // 2. 运行中的任务：通过 Future 取消（覆盖线程池队列中尚未执行的任务）
            MoveTask running = runningTasks.get(taskKey);
            if (running != null) {
                running.setCancelled(true);
                Future<?> future = running.getFuture();
                if (future != null) {
                    boolean mayInterruptIfRunning = true;
                    future.cancel(mayInterruptIfRunning);
                    log.info("[搬家队列] 运行中任务已通过Future取消, taskKey={}, futureCancelled={}", taskKey, future.isCancelled());
                } else if (running.getExecutingThread() != null) {
                    running.getExecutingThread().interrupt();
                    log.info("[搬家队列] 运行中任务已中断执行线程(降级), taskKey={}", taskKey);
                }
                log.info("[搬家队列] 运行中任务取消标志已设置, taskKey={}", taskKey);
                return true;
            }

            return false;
        } finally {
            queueLock.unlock();
        }
    }

    /**
     * 检查任务是否已被取消
     */
    public boolean isTaskCancelled(String taskKey) {
        queueLock.lock();
        try {
            MoveTask running = runningTasks.get(taskKey);
            if (running != null && running.isCancelled()) {
                return true;
            }
            for (MoveTask task : waitingQueue) {
                if (task.getTaskKey().equals(taskKey) && task.isCancelled()) {
                    return true;
                }
            }
            return false;
        } finally {
            queueLock.unlock();
        }
    }

    /**
     * 更新运行中任务的预估商品数量（解析完成后调用）
     */
    public void updateTaskProductCount(String taskKey, int productCount) {
        queueLock.lock();
        try {
            MoveTask running = runningTasks.get(taskKey);
            if (running != null) {
                running.setEstimatedProductCount(productCount);
                log.info("[搬家队列] 更新任务商品数, taskKey={}, productCount={}", taskKey, productCount);
            }
        } finally {
            queueLock.unlock();
        }
    }

    /**
     * 获取当前队列长度
     */
    public int getQueueSize() {
        queueLock.lock();
        try {
            return waitingQueue.size();
        } finally {
            queueLock.unlock();
        }
    }

    /**
     * 获取正在运行的任务数
     */
    public int getRunningCount() {
        int count = 0;
        for (MoveTask task : runningTasks.values()) {
            if (!task.isCancelled()) {
                count++;
            }
        }
        return count;
    }

    // ==================== 内部数据类 ====================

    @Data
    public static class MoveTask {
        private int taskId;
        private String taskKey;
        private long submitTime;
        private long startTime;
        private long endTime;
        private String status; // waiting / running / completed / cancelled
        private int queuePosition;
        private volatile boolean cancelled;
        private Thread executingThread;
        private Runnable runnable;
        private volatile Future<?> future;
        private volatile int estimatedProductCount;
    }

    @Data
    public static class MoveTaskStatus {
        private String taskKey;
        private String status; // waiting / running
        private int queuePosition;
        private long estimatedWaitSeconds;
    }
}
