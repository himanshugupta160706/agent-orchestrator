package com.zaalima.orchestrator.core;

import java.time.Duration;
import java.util.ArrayList;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.Objects;

/** One virtual thread per task; a semaphore caps how many run at once. */
public final class OrchestrationEngine implements AutoCloseable {
    public record Stats(int active, int waiting, int peak, long completed, long failed) {}

    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Semaphore permits;
    private final AtomicInteger active = new AtomicInteger();
    private final AtomicInteger waiting = new AtomicInteger();
    private final AtomicInteger peak = new AtomicInteger();
    private final LongAdder completed = new LongAdder();
    private final LongAdder failed = new LongAdder();

    public OrchestrationEngine(int maxInFlight) {
        if (maxInFlight < 1) {
            throw new IllegalArgumentException("maxInFlight must be at least 1");
        }
        this.permits = new Semaphore(maxInFlight);
    }

    public <T> Future<T> submit(Callable<T> task) {
        Objects.requireNonNull(task, "task");
        return executor.submit(() -> {
            waiting.incrementAndGet();
            try {
                permits.acquire();
            } finally {
                waiting.decrementAndGet();
            }
            try {
                peak.accumulateAndGet(active.incrementAndGet(), Math::max);
                T result = task.call();
                completed.increment();
                return result;
            } catch (Exception | Error e) {
                failed.increment();
                throw e;
            } finally {
                active.decrementAndGet();
                permits.release();
            }
        });
    }

    /** Runs fake I/O-bound agent tasks and returns the wall-clock time taken. */
    public Duration simulate(int tasks, Duration io) throws InterruptedException, ExecutionException {
        if (tasks < 1 || tasks > 100_000) {
            throw new IllegalArgumentException("tasks must be between 1 and 100000");
        }
        if (io == null || io.isNegative()) {
            throw new IllegalArgumentException("io duration must be zero or greater");
        }
        long start = System.nanoTime();
        var futures = new ArrayList<Future<?>>(tasks);
        boolean completedAll = false;
        try {
            for (int i = 0; i < tasks; i++) {
                futures.add(submit(() -> { Thread.sleep(io); return null; }));
            }
            for (var future : futures) future.get();
            completedAll = true;
            return Duration.ofNanos(System.nanoTime() - start);
        } finally {
            if (!completedAll) {
                futures.forEach(future -> future.cancel(true));
            }
        }
    }

    public Stats stats() { return new Stats(active.get(), waiting.get(), peak.get(), completed.sum(), failed.sum()); }

    @Override public void close() { executor.close(); }
}
