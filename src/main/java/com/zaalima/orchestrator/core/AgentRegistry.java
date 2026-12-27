package com.zaalima.orchestrator.core;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class AgentRegistry {
    public record Agent(String id, String name, String endpoint, Set<String> capabilities, Instant registeredAt) {}

    private final Map<String, Agent> byName = new ConcurrentHashMap<>();
    private volatile Consumer<Agent> listener = agent -> {};

    public void onRegister(Consumer<Agent> listener) { this.listener = listener; }

    /** Applies an agent learned from another node; the newest registration wins. */
    public void apply(Agent remote) {
        byName.merge(remote.name(), remote,
                (mine, theirs) -> theirs.registeredAt().isAfter(mine.registeredAt()) ? theirs : mine);
    }

    /** Registering the same name again updates the agent and keeps its id. */
    public Agent register(String name, String endpoint, Collection<String> capabilities) {
        if (name == null || name.isBlank() || endpoint == null || endpoint.isBlank()) {
            throw new IllegalArgumentException("name and endpoint are required");
        }
        Set<String> caps = capabilities == null ? Set.of() : Set.copyOf(capabilities);
        // The id comes from the name, so every node agrees on it.
        String id = UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        Agent agent = new Agent(id, name, endpoint, caps, Instant.now());
        byName.put(name, agent);
        listener.accept(agent);
        return agent;
    }

    public List<Agent> all() { return List.copyOf(byName.values()); }
}
