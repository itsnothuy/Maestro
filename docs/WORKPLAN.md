# Work Plan

## Milestones
- **M0 (week 1)**: core module stubs; Flyway V1; Jib build; CI green; /health.
- **M1 (weeks 2–3)**: mailbox claim, timers, Kafka wiring, IT smoke; basic traces/metrics.
- **M2 (weeks 4–5)**: retries/backoff, DLQ flow, crash/resume IT, dashboards, SLO probes.

## Definition of Done
- Gates pass: format, analysis, coverage ≥ 70%, ITs.
- Docs updated: ADR changes + CHANGELOG entry.
- Observability: spans and metrics for new paths.

## Test matrix
- Mailbox: 10k msgs, zero duplicates, p95 claim < 50ms.
- Kafka: per-actor ordering; EOS toggle verified.
- Timers: 10k in 2 mins, ≥99.5% on-time within 500ms.
- Chaos: kill consumer mid-run; recovery < 5s; no dup outputs.

## Deliverables
- Modules: actor-core, persistence-postgres, messaging-kafka, admin-api, it-tests.
- K8s manifests applied in a dev namespace; non-root verified by securityContext.