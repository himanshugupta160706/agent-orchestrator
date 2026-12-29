package com.zaalima.orchestrator.core;

import java.time.Instant;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class AgentRegistry {
    public record Agent(String id, String name, String endpoint, Set<String> capabilities, Instant registeredAt) {}

    private final Map<String, Agent> byName = new ConcurrentHashMap<>();
    private volatile Consumer<Agent> listener = agent -> {};

    public void onRegister(Consumer<Agent> listener) { this.listener = listener; }

    /** Applies an agent learned from another node; timestamps and then content break ties. */
    public void apply(Agent remote) {
        if (remote == null || remote.id() == null || remote.id().isBlank()
                || remote.name() == null || remote.name().isBlank()
                || remote.endpoint() == null || remote.endpoint().isBlank()
                || remote.registeredAt() == null || remote.capabilities() == null) {
            throw new IllegalArgumentException("remote agent is incomplete");
        }
        byName.merge(remote.name(), remote, (mine, theirs) -> {
            int byTime = theirs.registeredAt().compareTo(mine.registeredAt());
            if (byTime != 0) return byTime > 0 ? theirs : mine;
            int byEndpoint = theirs.endpoint().compareTo(mine.endpoint());
            if (byEndpoint != 0) return byEndpoint > 0 ? theirs : mine;
            String mineCapabilities = new TreeSet<>(mine.capabilities()).toString();
            String theirCapabilities = new TreeSet<>(theirs.capabilities()).toString();
            return theirCapabilities.compareTo(mineCapabilities) > 0 ? theirs : mine;
        });
    }

    /** Registering the same name again updates the agent and keeps its id. */
    public Agent register(String name, String endpoint, Collection<String> capabilities) {
        if (name == null || name.isBlank() || endpoint == null || endpoint.isBlank()) {
            throw new IllegalArgumentException("name and endpoint are required");
        }
        name = name.trim();
        endpoint = endpoint.trim();
        try {
            URI uri = new URI(endpoint);
            String scheme = uri.getScheme();
            if (!uri.isAbsolute() || uri.getHost() == null
                    || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
                throw new IllegalArgumentException("endpoint must be an absolute HTTP or HTTPS URL");
            }
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("endpoint is not a valid URL", e);
        }
        Set<String> caps;
        if (capabilities == null || capabilities.isEmpty()) {
            caps = Set.of();
        } else {
            var normalized = new TreeSet<String>();
            for (String capability : capabilities) {
                if (capability == null || capability.isBlank()) {
                    throw new IllegalArgumentException("capabilities must not contain blank values");
                }
                normalized.add(capability.trim());
            }
            caps = Collections.unmodifiableSet(normalized);
        }
        // The id comes from the name, so every node agrees on it.
        String id = UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        Agent agent = new Agent(id, name, endpoint, caps, Instant.now());
        byName.put(name, agent);
        listener.accept(agent);
        return agent;
    }

    public List<Agent> all() {
        return byName.values().stream().sorted(Comparator.comparing(Agent::name)).toList();
    }
}
