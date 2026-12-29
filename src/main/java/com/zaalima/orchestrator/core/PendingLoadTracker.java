package com.zaalima.orchestrator.core;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Tracks requests sent to nodes but not yet completed by their responses. */
public final class PendingLoadTracker {
    private final ConcurrentHashMap<String, Integer> counts = new ConcurrentHashMap<>();

    public void increment(String node) {
        requireNode(node);
        counts.compute(node, (key, current) -> current == null ? 1 : Math.addExact(current, 1));
    }

    public void decrement(String node) {
        requireNode(node);
        counts.compute(node, (key, current) -> {
            if (current == null || current == 0) {
                throw new IllegalStateException("no pending request recorded for node " + node);
            }
            return current == 1 ? null : current - 1;
        });
    }

    /** Returns an immutable point-in-time copy for load-balancing decisions. */
    public Map<String, Integer> snapshot() {
        return Map.copyOf(counts);
    }

    private static void requireNode(String node) {
        if (node == null || node.isBlank()) {
            throw new IllegalArgumentException("node must not be blank");
        }
    }
}
