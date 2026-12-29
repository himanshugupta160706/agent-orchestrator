package com.zaalima.orchestrator.cluster;

/** Parsed node heartbeat counters stored in Redis as four space-separated values. */
public record NodeState(int active, int waiting, long completed, long failed) {
    public NodeState {
        if (active < 0 || waiting < 0 || completed < 0 || failed < 0) {
            throw new IllegalArgumentException("node counters must not be negative");
        }
    }

    public int load() {
        return Math.addExact(active, waiting);
    }

    public String serialize() {
        return active + " " + waiting + " " + completed + " " + failed;
    }

    public static NodeState parse(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("heartbeat state is blank");
        }
        String[] fields = value.strip().split("\\s+");
        if (fields.length != 4) {
            throw new IllegalArgumentException("heartbeat state must contain four counters");
        }
        try {
            return new NodeState(Integer.parseInt(fields[0]), Integer.parseInt(fields[1]),
                    Long.parseLong(fields[2]), Long.parseLong(fields[3]));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("heartbeat state contains an invalid counter", e);
        }
    }
}
