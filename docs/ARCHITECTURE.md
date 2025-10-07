# Architecture Overview

## Goals
- Deterministic workflow logic with failure isolation per actor.
- Durable mailbox and timers with crash-safe resume.
- Backpressure that limits blast radius and preserves tail latency.

## High-level
- **Control plane**: admin API, shard leasing, placement.
- **Data plane**: actor runtime + mailbox/timers + Kafka activities.

```mermaid
flowchart LR
  K[Kafka (actorId-keyed)] -->|deliver| R[Runtime Node]
  R -->|claim SKIP LOCKED| M[(Postgres Mailbox)]
  R -->|read/write| S[(Actor State + History)]
  R -->|schedule| T[(Durable Timers)]
  R -->|OTLP| O[OTel Collector]

Actor semantics

One message at a time per actor; handler is pure (no I/O).

Side-effects recorded in outbox with idempotency; executors drain outbox.

Mailbox & timers (Postgres)

Claim algorithm uses SELECT … FOR UPDATE SKIP LOCKED to avoid duplicate work and head-of-line blocking.

Indexes by (shard_id, available_at) and (shard_id, fire_at); batch claim sizes tuneable.

Messaging (Kafka)

Key = namespace:actorId preserves per-actor order; partitions scale out.

Default at-least-once; EOS optional.

Backpressure

Per-actor mailbox cap (default 1k); overflow to DLQ with metadata (first/last offset, reason).

Shard-level token bucket; global admission control toggle.

Observability

Spans: mailbox.claim, actor.handle, timer.fire.

Metrics: queue depth, claim latency p95, timer lag p95/p99, retries, DLQ rate.

Security

JWT (iss/aud/exp) on admin endpoints; opaque IDs; audit trail for state transitions.

SLOs (initial)

Availability 99.9%. P95 schedule latency ≤ 250ms; P99 end-to-end ≤ 5s; timer fire lag ≤ 500ms.

Risks

Hot actors (skew) → shard rebalance; partition reshuffle if needed.

Timer storms → batch scans + adaptive jitter; cap concurrent fires.

References

Postgres SKIP LOCKED for work-stealing.

Kafka ordering/EOS docs.

OTel Java & Collector.