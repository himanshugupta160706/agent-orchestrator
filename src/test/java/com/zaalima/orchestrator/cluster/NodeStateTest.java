package com.zaalima.orchestrator.cluster;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class NodeStateTest {
    @Test void roundTripsHeartbeatCounters() {
        var state = new NodeState(3, 7, 120, 4);
        assertEquals(state, NodeState.parse(state.serialize()));
        assertEquals(10, state.load());
    }

    @Test void acceptsWhitespaceBetweenCounters() {
        assertEquals(new NodeState(1, 2, 3, 4), NodeState.parse(" 1   2  3 4 "));
    }

    @Test void rejectsMalformedAndNegativeHeartbeatCounters() {
        assertThrows(IllegalArgumentException.class, () -> NodeState.parse(null));
        assertThrows(IllegalArgumentException.class, () -> NodeState.parse("1 2 3"));
        assertThrows(IllegalArgumentException.class, () -> NodeState.parse("1 two 3 4"));
        assertThrows(IllegalArgumentException.class, () -> NodeState.parse("-1 2 3 4"));
        assertThrows(IllegalArgumentException.class, () -> new NodeState(1, -1, 0, 0));
    }

    @Test void requiresHeartbeatTtlToExceedPublishingInterval() {
        NodeHeartbeat.validateTiming(2_000, java.time.Duration.ofSeconds(6));
        assertThrows(IllegalArgumentException.class,
                () -> NodeHeartbeat.validateTiming(2_000, java.time.Duration.ofSeconds(2)));
        assertThrows(IllegalArgumentException.class,
                () -> NodeHeartbeat.validateTiming(0, java.time.Duration.ofSeconds(6)));
    }

    @Test void rejectsLoadOverflow() {
        var state = new NodeState(Integer.MAX_VALUE, 1, 0, 0);
        assertThrows(ArithmeticException.class, state::load);
    }
}
