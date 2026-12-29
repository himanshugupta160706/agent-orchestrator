package com.zaalima.orchestrator.web;

import static org.junit.jupiter.api.Assertions.*;

import com.zaalima.orchestrator.core.*;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class OrchestratorControllerTest {
    @Test void statsEndpointReturnsCurrentCountersForAuthorizedCaller() {
        try (var engine = new OrchestrationEngine(2)) {
            var controller = new OrchestratorController(new AgentRegistry(), engine,
                    new TokenVerifier("test-token"), new DistributedLock(new LockStore() {
                        @Override public boolean setIfAbsent(String key, String owner, Duration ttl) {
                            return true;
                        }
                        @Override public void deleteIfOwner(String key, String owner) { }
                    }));

            assertEquals(engine.stats(), controller.stats("test-token"));
            assertThrows(ResponseStatusException.class, () -> controller.stats("wrong-token"));
            assertThrows(ResponseStatusException.class, () -> controller.stats(null));
        }
    }
}
