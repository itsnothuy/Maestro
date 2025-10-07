# ADR-003: Kafka for ordered activities; per-actor keying; EOS optional

- **Status**: Accepted • **Date**: 2025-10-05
- **Decision drivers**
  - Need **per-actor ordering** and replayability.
  - Desire to start with **at-least-once** and add EOS when warranted.

## Context
Kafka guarantees total order **within a partition**. If we key records by `actorId`, all messages for that actor land in one partition and remain ordered. Exactly-once processing (read → process → write) requires **idempotent producers + transactions** and broker support.

## Decision
1. **Partitioning**: key = `namespace:actorId` to keep all messages of an actor on one partition (ordering). :contentReference[oaicite:15]{index=15}
2. **Semantics**:
   - Default **at-least-once** with application-level idempotency keys. :contentReference[oaicite:16]{index=16}
   - Feature flag `KAFKA_EOS=true` to enable producer transactions + consuming/producing offsets atomically for EOS pipelines. :contentReference[oaicite:17]{index=17}
3. **DLQ**: dedicated topics per namespace with headers for error class/stack/retry count; manual replayer job.
4. **Consumer settings**: `max.poll.interval.ms`, `max.poll.records`, `enable.auto.commit=false`; commit *after* durable state/outbox write.
5. **Producer settings**: `acks=all`, `enable.idempotence=true`, `max.in.flight.requests.per.connection=1` (when EOS), transaction id stable per instance. :contentReference[oaicite:18]{index=18}


## Consequences
- **Pros**: Natural per-actor order; scalable consumption; can evolve to EOS without redesign.
- **Cons**: EOS adds complexity and broker/version requirements.
- **Mitigations**: Keep EOS opt-in; centralize producer/consumer factories.

## Alternatives considered
- **NATS**: simpler ops but weaker persistent log semantics.
- **SQS**: FIFO queues offer ordering but with throughput trade-offs and different streaming model.

## Operationalization
- **Topics**: `af.<ns>.work`, `af.<ns>.dlq`, `af.<ns>.outbox`; retention 24–72h; compaction where appropriate.
- **Lag dashboards**: per group/partition; alert on sustained lag and rebalance churn.
- **Replay**: DLQ → retry topic with backoff after cause fix.

## References
- Kafka ordering guarantee (partition-level).
- EOS via transactions/idempotence (primary docs and references).