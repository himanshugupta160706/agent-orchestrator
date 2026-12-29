package com.zaalima.orchestrator.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class PendingLoadTrackerTest {
    @Test void concurrentIncrementsAndDecrementsRemainBalanced() throws Exception {
        var tracker = new PendingLoadTracker();
        int workers = 20;
        int operationsPerWorker = 500;
        try (var executor = Executors.newFixedThreadPool(workers)) {
            var increments = new ArrayList<java.util.concurrent.Future<?>>();
            for (int i = 0; i < workers; i++) {
                increments.add(executor.submit(() -> {
                    for (int j = 0; j < operationsPerWorker; j++) tracker.increment("node-a");
                }));
            }
            for (var future : increments) future.get();
            assertEquals(workers * operationsPerWorker, tracker.snapshot().get("node-a"));

            var decrements = new ArrayList<java.util.concurrent.Future<?>>();
            for (int i = 0; i < workers; i++) {
                decrements.add(executor.submit(() -> {
                    for (int j = 0; j < operationsPerWorker; j++) tracker.decrement("node-a");
                }));
            }
            for (var future : decrements) future.get();
        }
        assertTrue(tracker.snapshot().isEmpty(), "zero-count nodes should be removed");
    }

    @Test void rejectsUnbalancedDecrementsAndInvalidNodeNames() {
        var tracker = new PendingLoadTracker();
        assertThrows(IllegalStateException.class, () -> tracker.decrement("missing"));
        assertThrows(IllegalArgumentException.class, () -> tracker.increment(" "));
        assertThrows(IllegalArgumentException.class, () -> tracker.decrement(null));
    }

    @Test void snapshotIsImmutable() {
        var tracker = new PendingLoadTracker();
        tracker.increment("node-a");
        assertThrows(UnsupportedOperationException.class,
                () -> tracker.snapshot().put("node-b", 1));
    }
}
