package com.zaalima.orchestrator.cluster;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaalima.orchestrator.core.AgentRegistry;
import java.io.IOException;
import java.io.UncheckedIOException;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

/** Redis hash holds the agents; Pub/Sub tells running nodes about changes. */
@Configuration
public class ClusterSync {
    private static final String HASH = "orchestrator:agents";
    private static final String CHANNEL = "orchestrator:agent-events";

    private final AgentRegistry registry;
    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    public ClusterSync(AgentRegistry registry, StringRedisTemplate redis, ObjectMapper json) {
        this.registry = registry;
        this.redis = redis;
        this.json = json;
        registry.onRegister(this::publish);
    }

    private void publish(AgentRegistry.Agent agent) {
        try {
            String body = json.writeValueAsString(agent);
            redis.opsForHash().put(HASH, agent.name(), body);
            redis.convertAndSend(CHANNEL, body);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void receive(String body) {
        try {
            registry.apply(json.readValue(body, AgentRegistry.Agent.class));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Pub/Sub keeps no history, so a new node loads what already exists. */
    @EventListener(ApplicationReadyEvent.class)
    public void loadExisting() {
        redis.opsForHash().values(HASH).forEach(value -> receive((String) value));
    }

    @Bean
    RedisMessageListenerContainer agentEvents(RedisConnectionFactory factory) {
        var container = new RedisMessageListenerContainer();
        container.setConnectionFactory(factory);
        container.addMessageListener(
                (message, pattern) -> receive(new String(message.getBody(), java.nio.charset.StandardCharsets.UTF_8)),
                new ChannelTopic(CHANNEL));
        return container;
    }
}
