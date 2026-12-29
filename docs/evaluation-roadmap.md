# Operational structure and evaluation roadmap

## Operation
- Run: `docker compose up --build` (Redis plus two nodes).
- Health: `/actuator/health`. Live state: `dashboard/Dashboard.java`.
- Change flow: feature branch, signed commits, pull request, CI checks, merge.

## Proposed scoring matrix
| Area | Weight | Full marks when |
|---|---|---|
| Concurrency | 30 | 10k held requests with no failures |
| Distribution | 20 | Agents shared, lock exclusive, tasks balanced |
| Resilience | 20 | Breaker opens and recovers, bulkhead rejects overflow |
| Testing | 15 | CI green, pinning and leak tests pass |
| Delivery | 15 | Compose works, benchmark reported, history clear |
