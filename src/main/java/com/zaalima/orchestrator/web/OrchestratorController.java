package com.zaalima.orchestrator.web;

import com.zaalima.orchestrator.core.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.IntStream;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class OrchestratorController {
    public record RegisterRequest(String name, String endpoint, List<String> capabilities) {}

    private static final String HEADER = "X-Agent-Token";
    private final AgentRegistry registry;
    private final OrchestrationEngine engine;
    private final TokenVerifier verifier;
    private final DistributedLock lock;

    public OrchestratorController(AgentRegistry registry, OrchestrationEngine engine, TokenVerifier verifier,
                                  DistributedLock lock) {
        this.lock = lock;
        this.registry = registry;
        this.engine = engine;
        this.verifier = verifier;
    }

    @PostMapping("/agents")
    @ResponseStatus(HttpStatus.CREATED)
    public AgentRegistry.Agent register(@RequestHeader(value = HEADER, required = false) String token,
                                        @RequestBody RegisterRequest request) {
        authorize(token);
        try {
            return registry.register(request.name(), request.endpoint(), request.capabilities());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    @GetMapping("/agents")
    public List<AgentRegistry.Agent> agents(@RequestHeader(value = HEADER, required = false) String token) {
        authorize(token);
        return registry.all();
    }

    /** Returns current local task counters without starting a simulation. */
    @GetMapping("/stats")
    public OrchestrationEngine.Stats stats(
            @RequestHeader(value = HEADER, required = false) String token) {
        authorize(token);
        return engine.stats();
    }

    @PostMapping("/simulate")
    public Map<String, Object> simulate(@RequestHeader(value = HEADER, required = false) String token,
                                        @RequestParam(defaultValue = "10000") int tasks,
                                        @RequestParam(defaultValue = "1000") int millis)
            throws InterruptedException, ExecutionException {
        authorize(token);
        if (tasks < 1 || tasks > 100_000 || millis < 0 || millis > 10_000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "tasks 1-100000, millis 0-10000");
        }
        var elapsed = engine.simulate(tasks, Duration.ofMillis(millis));
        return Map.of("elapsedMs", elapsed.toMillis(), "stats", engine.stats());
    }

    @PostMapping("/fanout")
    public Map<String, Object> fanout(@RequestHeader(value = HEADER, required = false) String token,
                                      @RequestParam(defaultValue = "1000") int tasks,
                                      @RequestParam(defaultValue = "500") int millis)
            throws InterruptedException, ExecutionException, TimeoutException {
        authorize(token);
        if (tasks < 1 || tasks > 100_000 || millis < 0 || millis > 10_000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "tasks 1-100000, millis 0-10000");
        }
        List<Callable<Integer>> calls = IntStream.range(0, tasks)
                .<Callable<Integer>>mapToObj(i -> () -> { Thread.sleep(millis); return i; })
                .toList();
        long start = System.nanoTime();
        var results = FanOut.all(calls, Duration.ofSeconds(30));
        return Map.of("completed", results.size(), "elapsedMs", (System.nanoTime() - start) / 1_000_000);
    }

    /** Runs a job on only one node at a time; other nodes get 409. */
    @PostMapping("/jobs/{name}")
    public Map<String, Object> job(@RequestHeader(value = HEADER, required = false) String token,
                                   @PathVariable String name,
                                   @RequestParam(defaultValue = "5000") int millis) throws InterruptedException {
        authorize(token);
        if (millis < 0 || millis > 10_000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "millis 0-10000");
        boolean ran = lock.<InterruptedException>runExclusively(
                "lock:job:" + name, Duration.ofSeconds(30), () -> Thread.sleep(millis));
        if (!ran) throw new ResponseStatusException(HttpStatus.CONFLICT, "job is running elsewhere");
        return Map.of("job", name, "status", "done");
    }

    private void authorize(String token) {
        if (!verifier.matches(token)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
}
