package com.zaalima.orchestrator.core;

import java.util.*;

public final class LoadBalancer {
    private LoadBalancer() {}

    /** Lowest load wins. "pending" counts requests sent since the node last reported. */
    public static Optional<String> leastLoaded(Map<String, Integer> reported, Map<String, Integer> pending) {
        if (reported == null || reported.isEmpty()) return Optional.empty();
        Map<String, Integer> inFlight = pending == null ? Map.of() : pending;
        reported.forEach((node, load) -> {
            if (node == null || node.isBlank() || load == null || load < 0) {
                throw new IllegalArgumentException("reported loads require node names and non-negative values");
            }
        });
        inFlight.forEach((node, load) -> {
            if (node == null || node.isBlank() || load == null || load < 0) {
                throw new IllegalArgumentException("pending loads require node names and non-negative values");
            }
        });
        return reported.keySet().stream().min(Comparator
                .comparingLong((String node) -> (long) reported.get(node) + inFlight.getOrDefault(node, 0))
                .thenComparing(node -> node));
    }
}
