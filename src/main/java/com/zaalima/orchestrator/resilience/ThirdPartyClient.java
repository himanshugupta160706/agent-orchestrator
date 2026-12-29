package com.zaalima.orchestrator.resilience;

import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.bulkhead.BulkheadConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.concurrent.Callable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ThirdPartyClient {
    private final CircuitBreaker breaker = CircuitBreaker.of("third-party", CircuitBreakerConfig.custom()
            .slidingWindowSize(10).minimumNumberOfCalls(5).failureRateThreshold(50)
            .waitDurationInOpenState(Duration.ofSeconds(10))
            .permittedNumberOfCallsInHalfOpenState(2).build());
    private final Bulkhead bulkhead = Bulkhead.of("third-party", BulkheadConfig.custom()
            .maxConcurrentCalls(50).maxWaitDuration(Duration.ZERO).build());
    private final HttpClient http;
    private final URI uri;
    private final Duration requestTimeout;

    public ThirdPartyClient(@Value("${orchestrator.third-party-url}") String url,
                            @Value("${orchestrator.third-party-connect-timeout:2s}") Duration connectTimeout,
                            @Value("${orchestrator.third-party-request-timeout:2s}") Duration requestTimeout) {
        if (connectTimeout == null || connectTimeout.isZero() || connectTimeout.isNegative()
                || requestTimeout == null || requestTimeout.isZero() || requestTimeout.isNegative()) {
            throw new IllegalArgumentException("third-party timeouts must be positive");
        }
        this.uri = URI.create(url);
        String scheme = this.uri.getScheme();
        if (!this.uri.isAbsolute() || this.uri.getHost() == null
                || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
            throw new IllegalArgumentException("third-party URL must be an absolute HTTP or HTTPS URL");
        }
        this.requestTimeout = requestTimeout;
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(connectTimeout)
                .build();
    }

    public String call() throws Exception {
        Callable<String> request = () -> {
            var response = http.send(HttpRequest.newBuilder(uri).timeout(requestTimeout).build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IOException("third-party returned HTTP " + response.statusCode());
            }
            return response.body();
        };
        return Bulkhead.decorateCallable(bulkhead, CircuitBreaker.decorateCallable(breaker, request)).call();
    }
}
