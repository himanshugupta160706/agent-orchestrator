# Agent Orchestrator

Needs JDK 21 and Maven.

## Run
    export AGENT_TOKEN=change-me
    mvn verify
    mvn spring-boot:run

    curl -X POST localhost:8080/api/agents -H "X-Agent-Token: $AGENT_TOKEN" \
      -H "Content-Type: application/json" \
      -d '{"name":"analytics","endpoint":"http://localhost:7001","capabilities":["stats"]}'

    curl -X POST "localhost:8080/api/simulate?tasks=10000&millis=1000" -H "X-Agent-Token: $AGENT_TOKEN"
    curl localhost:8080/api/stats -H "X-Agent-Token: $AGENT_TOKEN"

gRPC: port 9090, `src/main/proto/agent.proto`, metadata key `x-agent-token`.
Traffic is plaintext for now; add TLS before using it outside your machine.

## Git setup (once)
    git config core.hooksPath .githooks
    git config gpg.format ssh
    git config user.signingkey ~/.ssh/id_ed25519.pub
    git config commit.gpgsign true

Add the same public key on GitHub as a **Signing key**.
Push the first commit to `main`, then use `feature/<name>` branches and pull requests.
In GitHub Settings > Rules, protect `main`: require a pull request (0 approvals if solo),
signed commits, and the `build` and `signed-commits` checks.
On a free account these rules are enforced only on public repositories.

## Note on the 10k target
The test and `/api/simulate` prove 10k concurrent *tasks*. The review asks for 10k concurrent
*connections*, which still needs a load test (k6 or Gatling) and a higher `ulimit -n`.

## Week 2
Needs **JDK 21 exactly** (preview API) and Redis:

    docker run -d -p 127.0.0.1:6379:6379 redis:7

Fan-out: `curl -X POST "localhost:8080/api/fanout?tasks=10000" -H "X-Agent-Token: $AGENT_TOKEN"`

Two-node check: start a second copy with `PORT=8081 GRPC_PORT=9091 mvn spring-boot:run`.
1. Register an agent on 8080, then `GET /api/agents` on 8081 should list it.
2. `POST /api/jobs/report` on both ports at once: one returns 200, the other 409.

10k connections (Linux or WSL): run `ulimit -n 20000` in both terminals, restart the app, then
`java load/LoadTest.java 10000`. A `serverPeak` near 10000 and `failed=0` is your evidence.

## Weeks 3 and 4
- Balanced task: `POST /api/tasks?millis=1000` (runs on the least-loaded node).
- Breaker demo: call `GET /api/external` repeatedly. With nothing on port 9999 you get 502, then 503.
- Compose: set `AGENT_TOKEN`, then `docker compose up --build`.
- Dashboard: `java dashboard/Dashboard.java`
- Benchmark: see `docs/benchmark-report.md`.
