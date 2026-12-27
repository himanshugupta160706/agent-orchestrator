package com.zaalima.orchestrator.core;

import java.time.Duration;
import java.util.UUID;

/** Lease lock. The TTL frees it if a node dies; the action must finish within the TTL. */
public final class DistributedLock {
    @FunctionalInterface
    public interface Action<X extends Exception> { void run() throws X; }

    private final LockStore store;

    public DistributedLock(LockStore store) { this.store = store; }

    public <X extends Exception> boolean runExclusively(String key, Duration ttl, Action<X> action) throws X {
        String owner = UUID.randomUUID().toString();
        if (!store.setIfAbsent(key, owner, ttl)) return false;
        try {
            action.run();
            return true;
        } finally {
            store.deleteIfOwner(key, owner);
        }
    }
}
