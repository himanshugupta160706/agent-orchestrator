# High-Concurrency Orchestrator Benchmarking Report

Method: 10,000 tasks, each waiting 100 ms. Virtual thread per task against a fixed pool of
200 platform threads. One JVM per mode: `java bench/Benchmark.java virtual` (or `platform`).
Heap excludes thread stacks. This measures the executors, not the full HTTP application.

## Results on my machine (fill in)
| Mode | Time ms | Tasks/s | Peak platform threads | Heap MB |
|---|---|---|---|---|
| virtual | | | | |
| platform | | | | |

Container memory (`docker stats`): 
10k connection test (`load/LoadTest.java`): ok=   failed=   serverPeak=

## Conclusion
Write this after filling the table. CPU-bound work would not show the same gain.
