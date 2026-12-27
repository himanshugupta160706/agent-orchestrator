package com.zaalima.orchestrator.cluster;

import com.zaalima.orchestrator.core.LockStore;
import java.time.Duration;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

@Component
public class RedisLockStore implements LockStore {
    private static final RedisScript<Long> RELEASE =
            RedisScript.of(new ClassPathResource("release-lock.lua"), Long.class);
    private final StringRedisTemplate redis;

    public RedisLockStore(StringRedisTemplate redis) { this.redis = redis; }

    @Override public boolean setIfAbsent(String key, String owner, Duration ttl) {
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, owner, ttl));
    }

    @Override public void deleteIfOwner(String key, String owner) {
        redis.execute(RELEASE, List.of(key), owner);
    }
}
