package com.zaalima.orchestrator.web;

import com.zaalima.orchestrator.cluster.NodeHeartbeat;
import com.zaalima.orchestrator.core.*;
import com.zaalima.orchestrator.resilience.ThirdPartyClient;
import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class ClusterController {
    private static final String HEADER = "X-Agent-Token";
    private final OrchestrationEngine engine;
    private final TokenVerifier verifier;
    private final NodeHeartbeat heartbeat;
    private final ThirdPartyClient thirdParty;
    private final String token;
    private final String self;
    private final Map<String, Integer> pending = new ConcurrentHashMap<>();
    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    public ClusterController(OrchestrationEngine engine, TokenVerifier verifier, NodeHeartbeat heartbeat,
                             ThirdPartyClient thirdParty, @Value("${orchestrator.agent-token}") String token,
                             @Value("${orchestrator.node-url}") String self) {
        this.engine = engine;
        this.verifier = verifier;
        this.heartbeat = heartbeat;
        this.thirdParty = thirdParty;
        this.token = token;
        this.self = self;
    }

    /** Sends the task to the least-loaded node. */
    @PostMapping("/tasks")
    public String route(@RequestHeader(value = HEADER, required = false) String given,
                        @RequestParam(defaultValue = "1000") int millis)
            throws IOException, InterruptedException {
        authorize(given);
        check(millis);
        String target = LoadBalancer.leastLoaded(heartbeat.loads(), pending).orElse(self);
        pending.merge(target, 1, Integer::sum);
        try {
            var request = HttpRequest.newBuilder(URI.create(target + "/api/tasks/execute?millis=" + millis))
                    .header(HEADER, token).POST(HttpRequest.BodyPublishers.noBody()).build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
            return response.body();
        } finally {
            pending.merge(target, -1, Integer::sum);
        }
    }

    @PostMapping("/tasks/execute")
    public Map<String, String> execute(@RequestHeader(value = HEADER, required = false) String given,
                                       @RequestParam(defaultValue = "1000") int millis)
            throws InterruptedException, ExecutionException {
        authorize(given);
        check(millis);
        engine.submit(() -> { Thread.sleep(millis); return null; }).get();
        return Map.of("node", self);
    }

    @GetMapping(value = "/cluster", produces = "text/plain")
    public String cluster(@RequestHeader(value = HEADER, required = false) String given) {
        authorize(given);
        return heartbeat.nodes().entrySet().stream()
                .map(node -> node.getKey() + " " + node.getValue())
                .collect(Collectors.joining("\n"));
    }

    @GetMapping("/external")
    public String external(@RequestHeader(value = HEADER, required = false) String given) {
        authorize(given);
        try {
            return thirdParty.call();
        } catch (CallNotPermittedException | BulkheadFullException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "third-party call failed");
        }
    }

    private void check(int millis) {
        if (millis < 0 || millis > 10_000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "millis 0-10000");
    }

    private void authorize(String given) {
        if (!verifier.matches(given)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
}
