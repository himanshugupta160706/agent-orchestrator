import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.concurrent.*;

/** Usage: java bench/Benchmark.java virtual|platform (one mode per JVM). */
public class Benchmark {
    public static void main(String[] args) throws Exception {
        String mode = args.length > 0 ? args[0] : "virtual";
        int tasks = 10_000;
        try (var pool = mode.equals("platform")
                ? Executors.newFixedThreadPool(200) : Executors.newVirtualThreadPerTaskExecutor()) {
            var futures = new ArrayList<Future<?>>(tasks);
            long start = System.nanoTime();
            for (int i = 0; i < tasks; i++) {
                futures.add(pool.submit(() -> { Thread.sleep(100); return null; }));
            }
            var memory = ManagementFactory.getMemoryMXBean();
            long heap = memory.getHeapMemoryUsage().getUsed();
            for (var future : futures) future.get();
            long ms = (System.nanoTime() - start) / 1_000_000;
            System.out.printf("mode=%s tasks=%d timeMs=%d tasksPerSec=%d peakPlatformThreads=%d heapMB=%d%n",
                    mode, tasks, ms, tasks * 1000L / ms,
                    ManagementFactory.getThreadMXBean().getPeakThreadCount(), heap / 1_000_000);
        }
    }
}
