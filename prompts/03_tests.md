# TEST & CHAOS PROMPT (integration, perf, chaos)

## Goals
Prove correctness and resilience of mailbox, timers, and Kafka integration with **repeatable** harnesses.

## What to generate
1) **Integration tests** (JUnit 5):
- Postgres via `PostgreSQLContainer` (16-alpine).
- Kafka via `KafkaContainer` (apache/kafka-native ≥ 3.8).
- Verify: SKIP LOCKED claim has no duplicates; per-actor ordering; EOS toggle. :contentReference[oaicite:18]{index=18}

2) **Performance harness**:
- Load 10k messages, 1k actors; measure schedule latency histogram; export Prometheus metrics.

3) **Chaos tests**:
- Kill consumer mid-run; simulate slow Postgres; timer storm with jittered backoff.
- Prove RTO ≤ 30 s for shard failover.

4) **Reporting**:
- JUnit XML; HTML test report; artifact upload in CI.

## Output protocol
- Generate code under `modules/it-tests/**`.
- Export a README with exact commands to run locally and in CI.
