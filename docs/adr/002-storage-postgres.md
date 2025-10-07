# ADR-002: PostgreSQL for durable actor state, mailbox, timers, and history

- **Status**: Accepted
- **Date**: 2025-10-05
- **Owners**: Data Platform, SRE

## Context
The orchestrator needs a **durable mailbox** with safe concurrency, **timers** that fire predictably, and **state/history** with transactional updates. PostgreSQL provides **row-level locking** and **`FOR UPDATE SKIP LOCKED`** to implement competing-consumer claims without head-of-line blocking or duplicates. :contentReference[oaicite:9]{index=9}

## Decision
1. **Version**: PostgreSQL **16+** (stability, performance).
2. **Claim pattern** (mailbox & timers): use CTE + `FOR UPDATE SKIP LOCKED` by shard and due-time:
   ```sql
   WITH c AS (
     SELECT msg_id
     FROM actor_mailbox
     WHERE shard_id = :shard AND available_at <= now()
     ORDER BY available_at, msg_id
     FOR UPDATE SKIP LOCKED
     LIMIT :batch
   )
   UPDATE actor_mailbox
   SET attempts = attempts + 1, claimed_by = :worker, claimed_at = now()
   WHERE msg_id IN (SELECT msg_id FROM c)
   RETURNING *;
Same pattern for actor_timers ordered by fire_at.
PostgreSQL

3. Schema:

actor_state(actor_id PK, version, blob, updated_at)

actor_mailbox(msg_id PK, actor_id, shard_id, available_at, attempts, payload, claimed_by, claimed_at)

actor_timers(timer_id PK, actor_id, shard_id, fire_at, payload, attempts)

actor_history(seq_id PK, actor_id, ts, event_type, payload)
Indices: (shard_id, available_at), (shard_id, fire_at), (actor_id, ts).

History retention: tiered—hot in primary; cold compacted; configurable TTL.

Vacuum/IO: tune autovacuum for mailbox/timers; monitor bloat; periodic compaction for history.

Transactions: Single-message handling updates state/history atomically; avoid cross-actor transactions.

Consequences

Pros: Simpler operational footprint; ACID semantics; SQL observability; efficient work-stealing with minimal duplicates.
PostgreSQL
+1

Cons: Timer churn can cause write amplification; need indexes and vacuum discipline; may need table partitioning at very high scale.

Mitigations: Partition by hash on shard_id; batch writes; archive history.

Alternatives considered

Dynamo-like TTL queues: easier ops but weaker transactions and complex idempotency.

Dedicated job broker: offloads scheduling but complicates deterministic replay.

Operationalization

Migrations: Flyway SQL; backward-compatible changes.

Observability: expose pg_stat_activity, lock wait, WAL rate; alert on claim p95 and timer lag.

Backups: nightly base + WAL archiving; quarterly restore drills.

References

SELECT … FOR UPDATE & SKIP LOCKED in PostgreSQL docs.
PostgreSQL
+1

Engineering discussion on SKIP LOCKED patterns.