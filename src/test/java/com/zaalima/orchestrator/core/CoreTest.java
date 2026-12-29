package com.zaalima.orchestrator.core;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class CoreTest {
    @Test void runsTenThousandTasksConcurrently() throws Exception {
        try (var engine = new OrchestrationEngine(20_000)) {
            var elapsed = engine.simulate(10_000, Duration.ofSeconds(2));
            System.out.println("10k tasks: " + elapsed.toMillis() + " ms, " + engine.stats());
            assertEquals(10_000, engine.stats().completed());
            assertTrue(elapsed.toSeconds() < 10);
        }
    }

    @Test void rejectsInvalidInFlightLimits() {
        assertThrows(IllegalArgumentException.class, () -> new OrchestrationEngine(0));
        assertThrows(IllegalArgumentException.class, () -> new OrchestrationEngine(-1));
    }

    @Test void respectsInFlightLimit() throws Exception {
        try (var engine = new OrchestrationEngine(5)) {
            engine.simulate(50, Duration.ofMillis(20));
            assertTrue(engine.stats().peak() <= 5);
        }
    }

    @Test void rejectsInvalidSimulationArguments() {
        try (var engine = new OrchestrationEngine(2)) {
            assertThrows(IllegalArgumentException.class, () -> engine.simulate(0, Duration.ZERO));
            assertThrows(IllegalArgumentException.class, () -> engine.simulate(100_001, Duration.ZERO));
            assertThrows(IllegalArgumentException.class, () -> engine.simulate(1, Duration.ofMillis(-1)));
            assertThrows(IllegalArgumentException.class, () -> engine.simulate(1, null));
        }
    }

    @Test void interruptionCancelsOutstandingSimulationTasks() throws Exception {
        try (var engine = new OrchestrationEngine(2)) {
            var outcome = new AtomicReference<Throwable>();
            Thread simulation = new Thread(() -> {
                try {
                    engine.simulate(100, Duration.ofSeconds(10));
                } catch (Throwable failure) {
                    outcome.set(failure);
                }
            });
            simulation.start();
            long deadline = System.nanoTime() + Duration.ofSeconds(2).toNanos();
            while (engine.stats().active() == 0 && System.nanoTime() < deadline) {
                Thread.onSpinWait();
            }
            assertTrue(engine.stats().active() > 0, "simulation did not start tasks");
            simulation.interrupt();
            simulation.join(2_000);
            assertFalse(simulation.isAlive(), "simulation thread did not stop");
            assertInstanceOf(InterruptedException.class, outcome.get());
            long cleanupDeadline = System.nanoTime() + Duration.ofSeconds(2).toNanos();
            while ((engine.stats().active() != 0 || engine.stats().waiting() != 0)
                    && System.nanoTime() < cleanupDeadline) {
                Thread.onSpinWait();
            }
            assertEquals(0, engine.stats().active());
            assertEquals(0, engine.stats().waiting());
        }
    }

    @Test void countsFailures() {
        try (var engine = new OrchestrationEngine(1)) {
            var future = engine.submit(() -> { throw new IllegalStateException("boom"); });
            assertThrows(ExecutionException.class, future::get);
            assertEquals(1, engine.stats().failed());
        }
    }

    @Test void countsErrorsAsFailedTasks() {
        try (var engine = new OrchestrationEngine(1)) {
            var future = engine.submit(() -> { throw new AssertionError("fatal task error"); });
            assertThrows(ExecutionException.class, future::get);
            assertEquals(1, engine.stats().failed());
        }
    }

    @Test void reRegistrationKeepsId() {
        var registry = new AgentRegistry();
        var first = registry.register("a", "http://one", List.of());
        var second = registry.register("a", "http://two", List.of());
        assertEquals(first.id(), second.id());
        assertEquals(1, registry.all().size());
    }

    @Test void registryReplicatesNewestAgentAndBreaksTimestampTiesDeterministically() {
        var registry = new AgentRegistry();
        var timestamp = java.time.Instant.parse("2026-01-01T00:00:00Z");
        String id = java.util.UUID.nameUUIDFromBytes("agent".getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        registry.apply(new AgentRegistry.Agent(id, "agent", "http://a.example", Set.of("stats"), timestamp));
        registry.apply(new AgentRegistry.Agent(id, "agent", "http://z.example", Set.of("stats"), timestamp));
        registry.apply(new AgentRegistry.Agent(id, "agent", "http://old.example", Set.of(), timestamp.minusSeconds(1)));
        assertEquals("http://z.example", registry.all().getFirst().endpoint());
        assertThrows(IllegalArgumentException.class, () -> registry.apply(null));
    }

    @Test void registryReturnsAgentsInStableNameOrder() {
        var registry = new AgentRegistry();
        registry.register("zeta", "http://localhost:7001", List.of());
        registry.register("alpha", "http://localhost:7002", List.of());
        registry.register("middle", "http://localhost:7003", List.of());
        assertEquals(List.of("alpha", "middle", "zeta"),
                registry.all().stream().map(AgentRegistry.Agent::name).toList());
    }

    @Test void registryCopiesAndNormalizesCapabilities() {
        var registry = new AgentRegistry();
        var capabilities = new java.util.ArrayList<>(List.of(" stats ", "metrics", "stats"));
        var agent = registry.register("agent", "http://localhost:7001", capabilities);
        capabilities.clear();
        assertEquals(List.of("metrics", "stats"), List.copyOf(agent.capabilities()));
        assertThrows(UnsupportedOperationException.class,
                () -> agent.capabilities().add("admin"));
        assertThrows(IllegalArgumentException.class,
                () -> registry.register("other", "http://localhost:7002", List.of(" ")));
    }

    @Test void registryRejectsInvalidAgentEndpoints() {
        var registry = new AgentRegistry();
        assertThrows(IllegalArgumentException.class,
                () -> registry.register("agent", "localhost:8080", List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> registry.register("agent", "file:///tmp/agent", List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> registry.register("agent", "http://", List.of()));
    }

    @Test void rejectsWrongToken() {
        var verifier = new TokenVerifier("secret");
        assertTrue(verifier.matches("secret"));
        assertFalse(verifier.matches("nope"));
        assertFalse(verifier.matches(null));
    }
}
