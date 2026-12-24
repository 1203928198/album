package com.example.ht.product.search;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Keeps the original relevance order inside each owner while interleaving
 * one result from every owner in the requested owner order.
 */
public final class ImageSearchRoundRobinSorter {

    private ImageSearchRoundRobinSorter() {
    }

    public static <T, K> List<T> order(
            List<T> items,
            Collection<K> preferredOwnerOrder,
            Function<T, K> ownerExtractor
    ) {
        Objects.requireNonNull(ownerExtractor, "ownerExtractor");
        if (items == null || items.isEmpty()) {
            return new ArrayList<>();
        }

        Map<K, Deque<T>> queuesByOwner = new LinkedHashMap<>();
        if (preferredOwnerOrder != null) {
            for (K ownerId : preferredOwnerOrder) {
                if (ownerId != null) {
                    queuesByOwner.putIfAbsent(ownerId, new ArrayDeque<>());
                }
            }
        }

        List<T> itemsWithoutOwner = new ArrayList<>();
        for (T item : items) {
            if (item == null) {
                continue;
            }
            K ownerId = ownerExtractor.apply(item);
            if (ownerId == null) {
                itemsWithoutOwner.add(item);
                continue;
            }
            queuesByOwner.computeIfAbsent(ownerId, ignored -> new ArrayDeque<>()).addLast(item);
        }

        List<T> ordered = new ArrayList<>(items.size());
        boolean appended;
        do {
            appended = false;
            for (Deque<T> queue : queuesByOwner.values()) {
                T item = queue.pollFirst();
                if (item != null) {
                    ordered.add(item);
                    appended = true;
                }
            }
        } while (appended);

        // This should not occur after owner filtering, but retaining these
        // records is safer than silently losing a valid hydrated product.
        ordered.addAll(itemsWithoutOwner);
        return ordered;
    }
}
