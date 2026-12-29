package com.zaalima.orchestrator.cluster;

import com.zaalima.orchestrator.core.OrchestrationEngine;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Each node publishes its state with a short TTL, so dead nodes drop out. */
@Configuration
@EnableScheduling
public class NodeHeartbeat {
    private static final String NODES = "orchestrator:nodes";
    private static final String PREFIX = "orchestrator:node:";

    private final StringRedisTemplate redis;
    private final OrchestrationEngine engine;
    private final String self;
    private final Duration ttl;

    public NodeHeartbeat(StringRedisTemplate redis, OrchestrationEngine engine,
                         @Value("${orchestrator.node-url}") String self,
                         @Value("${orchestrator.heartbeat.ttl:6s}") Duration ttl,
                         @Value("${orchestrator.heartbeat.interval-ms:2000}") long intervalMs) {
        validateTiming(intervalMs, ttl);
        this.redis = redis;
        this.engine = engine;
        this.self = self;
        this.ttl = ttl;
    }

    static void validateTiming(long intervalMs, Duration ttl) {
        if (intervalMs < 1 || ttl == null || ttl.isNegative() || ttl.isZero()
                || ttl.toMillis() <= intervalMs) {
            throw new IllegalArgumentException("heartbeat TTL must be greater than a positive interval");
        }
    }

    @Scheduled(fixedRateString = "${orchestrator.heartbeat.interval-ms:2000}")
    public void beat() {
        var s = engine.stats();
        redis.opsForValue().set(PREFIX + self,
                new NodeState(s.active(), s.waiting(), s.completed(), s.failed()).serialize(), ttl);
        redis.opsForSet().add(NODES, self);
    }

    /** Node URL to "running waiting completed failed". */
    public Map<String, String> nodes() {
        var result = new TreeMap<String, String>();
        for (String node : redis.opsForSet().members(NODES)) {
            String state = redis.opsForValue().get(PREFIX + node);
            if (state == null) redis.opsForSet().remove(NODES, node);
            else result.put(node, state);
        }
        return result;
    }

    public Map<String, Integer> loads() {
        var loads = new HashMap<String, Integer>();
        nodes().forEach((node, state) -> {
            try {
                loads.put(node, NodeState.parse(state).load());
            } catch (IllegalArgumentException invalidState) {
                redis.opsForSet().remove(NODES, node);
            }
        });
        return loads;
    }
}
