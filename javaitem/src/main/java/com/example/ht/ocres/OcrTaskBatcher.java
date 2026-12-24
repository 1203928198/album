package com.example.ht.ocres;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.ToLongFunction;

/** A deadline measured from the first delivery, rather than an idle timeout. */
public final class OcrTaskBatcher {
    private OcrTaskBatcher() {}
    public static <T> List<T> collect(BlockingQueue<T> queue, int limit, long waitMs) throws InterruptedException {
        if (limit < 1 || waitMs < 0) throw new IllegalArgumentException("Invalid batch bounds");
        T first = queue.poll(100, TimeUnit.MILLISECONDS);
        if (first == null) return Collections.emptyList();
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(waitMs);
        List<T> batch = new ArrayList<>(); batch.add(first);
        while (batch.size() < limit) {
            queue.drainTo(batch, limit - batch.size());
            if (batch.size() == limit) break;
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) break;
            T next = queue.poll(remaining, TimeUnit.NANOSECONDS);
            if (next == null) break;
            batch.add(next);
        }
        return batch;
    }
    public static <T> List<List<T>> partition(List<T> batch, int threads, ToLongFunction<T> id) {
        List<List<T>> groups = new ArrayList<>();
        for (int i=0;i<threads;i++) groups.add(new ArrayList<>());
        for (T item:batch) groups.get((int)Math.floorMod(id.applyAsLong(item),(long)threads)).add(item);
        return groups;
    }
}
