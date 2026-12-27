package com.zaalima.orchestrator.core;

import java.time.Duration;

public interface LockStore {
    boolean setIfAbsent(String key, String owner, Duration ttl);
    void deleteIfOwner(String key, String owner);
}
