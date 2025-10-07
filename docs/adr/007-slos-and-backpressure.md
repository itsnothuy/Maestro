# ADR-007: SLOs, burn-rate alerting, and backpressure policy

- **Status**: Accepted
- **Date**: 2025-10-05
- **Owners**: SRE, Observability Lead

## Context
We need explicit **SLIs/SLOs** for scheduling latency, timer lag, end-to-end latency, and availability. Alerting should be tied to **error-budget burn rate** rather than raw error counts to minimize toil and maximize user impact alignment. We also require a principled capacity model and **backpressure** rules.

## Decision
1. **SLOs (initial)**
   - Availability ≥ **99.9%** monthly.
   - **Task schedule latency** P95 ≤ **200 ms**, P99 ≤ **500 ms** at target concurrency.
   - **Timer fire delay** P95 ≤ **250 ms**, P99 ≤ **1 s** up to 10k active timers.
   - **End-to-end short workflows** P99 ≤ **60 s**.
2. **Alerting**: multi-window **burn-rate** paging per SRE workbook (page when ≥14.4 over 1h **and** ≥6 over 6h for a 99.9% SLO; ticket on slow-burn ≥1 over 72h). :contentReference[oaicite:46]{index=46}
3. **Capacity**: apply **Little’s Law** `L = λ W` to set worker concurrency and queue headroom; maintain ≥30% CPU & queue headroom; shed load when thresholds exceed limits. :contentReference[oaicite:47]{index=47}
4. **Backpressure**: per-actor mailbox caps; shard token-bucket; global admission control; DLQ overflow on persistent failure.
5. **Probes & resiliency**: use Kubernetes liveness/readiness/startup probes as documented; startup probes guard cold starts; liveness resets wedged handlers; readiness gates traffic. :contentReference[oaicite:48]{index=48}

## Consequences
- **Pros**: User-centric alerts; predictable latency targets; principled scaling using queueing theory.
- **Cons**: Burn-rate tuning requires iteration; strict caps can drop/defer low-priority traffic.

## Alternatives considered
- Static error-rate paging (noisy and misaligned with user impact).
- Infinite queues (hide overload; worsen tail latency).

## Operationalization
- **Metrics**: histograms for schedule latency & timer lag; counters for retry results; gauges for mailbox depth and ownership churn.
- **Dashboards**: SLO overview, scheduler, timers, retries, storage, Kafka lag.
- **Runbooks**: timer storms, hot actors/shards, retry storms (see OPERATIONS.md).
- **Observability stack**: OTLP → Collector → Tempo/Jaeger + Prometheus + Loki.

## References
- Google SRE workbook — **Alerting on SLOs** (burn-rate). :contentReference[oaicite:49]{index=49}
- Datadog write-up on burn-rate intuition (background). :contentReference[oaicite:50]{index=50}
- Little’s Law (queueing theory). :contentReference[oaicite:51]{index=51}
- Kubernetes probes semantics. :contentReference[oaicite:52]{index=52}
