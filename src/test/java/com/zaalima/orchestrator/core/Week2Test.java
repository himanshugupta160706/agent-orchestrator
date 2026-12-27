package com.zaalima.orchestrator.core;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class Week2Test {
    private static final Callable<Integer> SLOW = () -> { Thread.sleep(10_000); return 0; };

    @Test void joinsTenThousandSubtasksInOrder() throws Exception {
        List<Callable<Integer>> calls = IntStream.range(0, 10_000)
                .<Callable<Integer>>mapToObj(i -> () -> { Thread.sleep(500); return i; }).toList();
        var results = FanOut.all(calls, Duration.ofSeconds(10));
        assertEquals(10_000, results.size());
        assertEquals(9_999, results.get(9_999));
    }

    @Test void oneFailureCancelsSiblings() {
        List<Callable<Integer>> calls = List.of(SLOW, () -> { throw new IllegalStateException("boom"); });
        assertTimeout(Duration.ofSeconds(3), () -> assertThrows(ExecutionException.class,
                () -> FanOut.all(calls, Duration.ofSeconds(30))));
    }

    @Test void deadlineCancelsSubtasks() {
        assertTimeout(Duration.ofSeconds(3), () -> assertThrows(TimeoutException.class,
                () -> FanOut.all(List.of(SLOW), Duration.ofMillis(100))));
    }

    @Test void lockExcludesOthersAndReleasesAfterFailure() {
        var owners = new ConcurrentHashMap<String, String>();
        var lock = new DistributedLock(new LockStore() {
            public boolean setIfAbsent(String k, String o, Duration t) { return owners.putIfAbsent(k, o) == null; }
            public void deleteIfOwner(String k, String o) { owners.remove(k, o); }
        });
        var ttl = Duration.ofSeconds(5);
        lock.<RuntimeException>runExclusively("k", ttl, () ->
                assertFalse(lock.<RuntimeException>runExclusively("k", ttl, () -> fail())));
        assertThrows(IllegalStateException.class, () -> lock.<RuntimeException>runExclusively("k", ttl,
                () -> { throw new IllegalStateException(); }));
        assertTrue(owners.isEmpty());
    }
}
