package com.zaalima.orchestrator.core;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.*;

/** Forks all calls in one scope. The first failure or the deadline cancels the rest. */
public final class FanOut {
    private FanOut() {}

    public static <T> List<T> all(List<? extends Callable<T>> calls, Duration timeout)
            throws InterruptedException, ExecutionException, TimeoutException {
        try (var scope = new StructuredTaskScope.ShutdownOnFailure()) {
            List<StructuredTaskScope.Subtask<T>> subtasks = calls.stream()
                    .map(call -> scope.<T>fork(call))
                    .toList();
            scope.joinUntil(Instant.now().plus(timeout));
            scope.throwIfFailed();
            return subtasks.stream().map(StructuredTaskScope.Subtask::get).toList();
        }
    }
}
