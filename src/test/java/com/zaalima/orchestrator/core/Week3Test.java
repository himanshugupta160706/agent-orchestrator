package com.zaalima.orchestrator.core;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.time.Duration;
import java.util.Map;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordingFile;
import org.junit.jupiter.api.Test;

class Week3Test {
    interface Work { void run() throws Exception; }

    private static long pinnedEvents(Work work) throws Exception {
        var file = Files.createTempFile("pin", ".jfr");
        try (var recording = new Recording()) {
            recording.enable("jdk.VirtualThreadPinned").withoutThreshold();
            recording.start();
            work.run();
            recording.stop();
            recording.dump(file);
            return RecordingFile.readAllEvents(file).stream()
                    .filter(e -> e.getEventType().getName().equals("jdk.VirtualThreadPinned")).count();
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test void engineTasksDoNotPin() throws Exception {
        assertEquals(0, pinnedEvents(() -> {
            try (var engine = new OrchestrationEngine(100)) {
                engine.simulate(1_000, Duration.ofMillis(20));
            }
        }));
    }

    /** Control: proves the detector sees pinning on Java 21. */
    @Test void detectorCatchesPinning() throws Exception {
        assertTrue(pinnedEvents(() -> {
            var monitor = new Object();
            Thread.ofVirtual().start(() -> {
                synchronized (monitor) {
                    try { Thread.sleep(50); } catch (InterruptedException ignored) { }
                }
            }).join();
        }) > 0);
    }

    @Test void repeatedLoadLeavesNothingBehind() throws Exception {
        try (var engine = new OrchestrationEngine(20_000)) {
            engine.simulate(10_000, Duration.ofMillis(10));
            long before = usedHeap();
            for (int i = 0; i < 5; i++) engine.simulate(10_000, Duration.ofMillis(10));
            assertEquals(0, engine.stats().active());
            assertEquals(0, engine.stats().waiting());
            assertTrue(usedHeap() - before < 50_000_000, "heap kept growing");
        }
    }

    @Test void balancesWithoutIntegerOverflowAndRejectsNegativeLoads() {
        assertEquals("b", LoadBalancer.leastLoaded(
                Map.of("a", Integer.MAX_VALUE, "b", Integer.MAX_VALUE - 1),
                Map.of("b", 10)).orElseThrow());
        assertThrows(IllegalArgumentException.class,
                () -> LoadBalancer.leastLoaded(Map.of("a", -1), Map.of()));
        assertTrue(LoadBalancer.leastLoaded(null, Map.of()).isEmpty());
    }

    private static long usedHeap() {
        System.gc();
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    @Test void picksLeastLoadedNode() {
        var reported = Map.of("a", 5, "b", 2);
        assertEquals("b", LoadBalancer.leastLoaded(reported, Map.of()).orElseThrow());
        assertEquals("a", LoadBalancer.leastLoaded(reported, Map.of("b", 4)).orElseThrow());
        assertTrue(LoadBalancer.leastLoaded(Map.of(), Map.of()).isEmpty());
    }
}
