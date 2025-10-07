# PLAN THE ENGINE (multi-file, evidence-anchored)

You are the lead platform architect. Read the repo instructions and ADRs. Produce a precise, implementable plan with files and acceptance criteria.

## Inputs (treat as ground truth)
- Language/build: Java 21 + Maven, JUnit 5 after dep smoke tests. Virtual Threads are available and stable in 21.
- Storage: PostgreSQL with `SELECT … FOR UPDATE SKIP LOCKED` for mailbox/timer claims (lock-free work stealing).
- Messaging: Kafka keyed by actorId (ordering within partition), at-least-once default, EOS optional (idempotent producer + transactions).
- Observability: OpenTelemetry (OTLP) → Collector (Tempo/Jaeger + Prometheus).
- Containers: Jib + distroless Java 21; K8s non-root + probes.
- CI: GitHub Actions (`ci.yml`) running format, analysis, coverage, ITs.

## Deliverables (write these files)
1. `docs/ARCHITECTURE.md` (1200–1800 words)
   - Control vs data plane, module diagram.
   - Actor lifecycle, message flow, retry/backoff, saga/compensation.
   - Durable mailbox schema and claim algorithm (SQL sketch).
   - Timers (density targets, lag SLO, jitter).
   - Backpressure policy (per-actor caps, DLQ strategy).
   - Security, tenancy, secrets, audit.
2. `docs/WORKPLAN.md` (800–1200 words)
   - Module breakdown, milestones (M0–M2), Definition of Done for each.
   - Test matrix (unit, ITs, chaos) + target timings and dataset sizes.
3. `docs/RISKS.md` (600–900 words)
   - Top 12 risks (tech + org). For each: likelihood/impact, mitigations, owner, check date.
4. `docs/SLOs.md` (400–700 words)
   - SLIs (P95 schedule latency, P99 e2e, timer lag, error-budget burn).
   - Initial targets; alert thresholds; headroom policy.

## Output protocol
- Step 1: Print a **file tree + one-line summaries**.
- Step 2: Emit full contents for each file in order.
- Respect file budget: ≤ 6 files unless asked to continue.

## Writing rules
- Short paragraphs (3–5 sentences). Use bullet lists for steps and trade-offs.
- Include mermaid diagrams where helpful (sequence + component).
- Use vocabulary from ADRs verbatim for consistency.

## Non-goals
- No multi-language SDKs; no heavy control plane; no bespoke storage.
