package com.zaalima.orchestrator;

import com.zaalima.orchestrator.core.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class OrchestratorApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrchestratorApplication.class, args);
    }

    @Bean AgentRegistry agentRegistry() { return new AgentRegistry(); }

    @Bean(destroyMethod = "close")
    OrchestrationEngine engine(@Value("${orchestrator.max-in-flight}") int max) {
        return new OrchestrationEngine(max);
    }

    @Bean DistributedLock distributedLock(LockStore store) { return new DistributedLock(store); }

    @Bean TokenVerifier tokenVerifier(@Value("${orchestrator.agent-token}") String token) {
        return new TokenVerifier(token);
    }
}
