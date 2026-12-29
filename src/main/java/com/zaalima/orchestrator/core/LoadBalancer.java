package com.zaalima.orchestrator.core;

import java.util.*;
import java.util.function.Function;

public final class LoadBalancer {
    private LoadBalancer() {}

    /** Lowest load wins. "pending" counts requests sent since the node last reported. */
    public static Optional<String> leastLoaded(Map<String, Integer> reported, Map<String, Integer> pending) {
        return reported.keySet().stream().min(Comparator
                .<String>comparingInt(node -> reported.get(node) + pending.getOrDefault(node, 0))
                .thenComparing(Function.identity()));
    }
}
