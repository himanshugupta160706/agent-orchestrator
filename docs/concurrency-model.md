# Concurrency model (for peer review)

| Concern | Choice | Why |
|---|---|---|
| Request handling | One virtual thread per request (Tomcat, gRPC) | Blocking I/O parks the virtual thread, not an OS thread |
| Back-pressure | Semaphore in `OrchestrationEngine` | Threads are cheap, downstream resources are not |
| Fan-out | `StructuredTaskScope.ShutdownOnFailure` | No subtask outlives its scope; failure or deadline cancels siblings |
| Cluster state | Redis hash plus Pub/Sub | Hash for late joiners, Pub/Sub for live updates |
| Mutual exclusion | `SET NX PX` and owner-checked Lua release | A node cannot release another node's lock |

## Known limits
- The lock is a lease with no renewal or fencing token. A job longer than the TTL can overlap.
- A single Redis instance is a single point of failure.
- `FanOut` does not use the engine's semaphore; the API caps the fan-out size instead.
- Structured concurrency is a preview API in Java 21, so build and run on JDK 21 exactly.
