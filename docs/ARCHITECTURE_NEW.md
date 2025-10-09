# Architecture Overview

## Goals
- Deterministic workflow logic with failure isolation per actor.
- Durable mailbox and timers with crash-safe resume.
- Backpressure that limits blast radius and preserves tail latency.

## Control vs Data Plane

**Control Plane** handles lifecycle and placement:
- Admin API (Javalin HTTP) for actor creation, inspection, manual operations
- Shard assignment and rebalancing based on load
- Health checks, metrics export, and operational dashboards

**Data Plane** executes actor logic:
- Message processing through Kafka consumers (per namespace)
- Durable mailbox/timer claims via PostgreSQL work-stealing
- Actor state persistence and event history
- Outbox pattern for side-effects with idempotency

## Module Diagram

```mermaid
flowchart TB
    subgraph "Control Plane"
        A[admin-api<br/>Javalin HTTP] --> AC[actor-core<br/>Actor&lt;M&gt; interface]
    end
    
    subgraph "Data Plane"
        AC --> PP[persistence-postgres<br/>Mailbox, Timers, State]
        AC --> MK[messaging-kafka<br/>af.&lt;ns&gt;.work topics]
        AC --> OB[observability<br/>OpenTelemetry OTLP]
    end
    
    subgraph "Development"
        SDK[sdk-java<br/>Workflow&lt;M&gt; DSL] --> AC
        IT[it-tests<br/>Testcontainers] --> AC
    end
```

## Actor Message Flow (dev namespace example)

```mermaid
sequenceDiagram
    participant C as Client
    participant API as Admin API
    participant K as Kafka af.dev.work
    participant R as Runtime Node
    participant DB as PostgreSQL
    
    C->>API: POST /actors/dev/order-123/messages
    API->>K: produce(key="dev:order-123", message)
    K->>R: consume(partition for order-123)
    R->>DB: INSERT INTO actor_mailbox(namespace='dev', actor_id='order-123')
    
    loop Message Processing
        R->>DB: SELECT ... FOR UPDATE SKIP LOCKED
        R->>R: actor.onMessage(msg, enqueuedAt)
        R->>DB: UPDATE actor_snapshot, INSERT actor_events
        R->>DB: INSERT INTO outbox (side-effects)
    end
```

## Actor Semantics

**Pure Handlers**: Actor implementations are deterministic functions with no I/O:
```java
public interface Actor<M> {
  String id();
  CompletableFuture<Void> onMessage(M msg, Instant enqueuedAt);
}
```

**Side-effects via Outbox**: External calls recorded with idempotency keys:
- Actor emits effects to `outbox` table during message processing
- Separate executors drain outbox and perform external operations
- Completion status recorded back to outbox for exactly-once semantics

## Durable Mailbox Schema and Claim Algorithm

**Core Tables**:
```sql
-- Messages waiting for processing
CREATE TABLE actor_mailbox(
  shard_id   TEXT NOT NULL,           -- work distribution
  msg_id     BIGSERIAL PRIMARY KEY,
  namespace  TEXT NOT NULL,           -- tenant isolation (e.g., 'dev')
  actor_id   TEXT NOT NULL,           -- business key
  payload    BYTEA NOT NULL,          -- serialized message
  available_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  attempts   INT NOT NULL DEFAULT 0
);
CREATE INDEX idx_mailbox_shard_due ON actor_mailbox(shard_id, available_at);

-- Actor state snapshots
CREATE TABLE actor_snapshot(
  namespace TEXT NOT NULL,
  actor_id  TEXT NOT NULL,
  version   BIGINT NOT NULL DEFAULT 0,
  state     BYTEA  NOT NULL,          -- serialized actor state
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY(namespace, actor_id)
);

-- Event history for replay/audit
CREATE TABLE actor_events(
  namespace TEXT NOT NULL,
  actor_id  TEXT NOT NULL,
  seq       BIGSERIAL,
  event     BYTEA NOT NULL,
  ts        TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY(namespace, actor_id, seq)
);
```

**Claim Algorithm** (PostgreSQL `FOR UPDATE SKIP LOCKED`):
```sql
-- Atomic claim of work batch to avoid duplicates
WITH claimed AS (
  SELECT msg_id
  FROM actor_mailbox
  WHERE shard_id = :shard 
    AND available_at <= now()
    AND namespace = :namespace        -- dev namespace isolation
  ORDER BY available_at, msg_id
  FOR UPDATE SKIP LOCKED
  LIMIT :batch_size
)
UPDATE actor_mailbox
SET attempts = attempts + 1, 
    claimed_by = :worker_id, 
    claimed_at = now()
WHERE msg_id IN (SELECT msg_id FROM claimed)
RETURNING *;
```

## Durable Timers

**Schema**:
```sql
CREATE TABLE durable_timers(
  shard_id   TEXT NOT NULL,
  timer_id   BIGSERIAL PRIMARY KEY,
  namespace  TEXT NOT NULL,           -- 'dev' namespace
  actor_id   TEXT NOT NULL,
  name       TEXT NOT NULL,           -- timer identifier
  fire_at    TIMESTAMPTZ NOT NULL,
  attrs      JSONB NOT NULL DEFAULT '{}'::jsonb
);
CREATE INDEX idx_timers_shard_fire ON durable_timers(shard_id, fire_at);
```

**Density Targets**: 10k active timers per node, scan efficiency with batch claims
**SLO**: P95 fire lag ≤ 250ms, P99 ≤ 500ms
**Jitter**: ±10% to prevent thundering herd on scheduled fires

## Messaging (Kafka) with dev namespace

**Topic Structure**:
- `af.dev.work` - primary message flow for dev namespace
- `af.dev.dlq` - dead letter queue for failed messages  
- `af.dev.outbox` - side-effects and external integrations

**Ordering Guarantee**: 
- Key = `namespace:actorId` (e.g., `dev:order-123`)
- All messages for an actor land on same partition
- Total ordering within partition preserves actor message sequence

**Consumer Configuration**:
```java
props.put("max.poll.interval.ms", 30000);      // prevent rebalance storms
props.put("max.poll.records", 100);            // batch size tuning
props.put("enable.auto.commit", false);        // manual commit after durable write
```

**EOS (Optional)**: Idempotent producer + transactions when `KAFKA_EOS=true`

## Backpressure Policy

**Per-Actor Limits**:
- Mailbox cap: 1000 messages per actor (configurable)
- Overflow behavior: reject new messages with 429, metadata to DLQ

**Shard-Level Controls**:
- Token bucket per shard to limit claim rate
- Global admission control toggle for emergency load shedding

**DLQ Strategy**:
- Message metadata: first/last offset, retry count, error reason
- Manual replay jobs for recovered failures
- Retention: 7 days for investigation

## Security, Tenancy, and Audit

**Authentication**: JWT tokens on admin API endpoints
- Required claims: `iss` (issuer), `aud` (audience), `exp` (expiration)
- Namespace authorization: JWT subject must have access to target namespace

**Tenancy**: 
- Namespace-based isolation at database and Kafka topic level
- Dev namespace (`dev`) for development/testing
- Production namespaces with strict access controls

**Audit Trail**:
- All state transitions logged to `actor_events` table
- Structured logs with correlation IDs for trace analysis
- Admin operations logged with user context

## Retry/Backoff and Saga/Compensation

**Retry Policy**:
- Exponential backoff: `delay = base_delay * (2^attempt)` with jitter
- Max attempts: 5 (configurable per message type)
- Backoff cap: 300 seconds maximum delay

**Saga Pattern**:
- Compensation actions stored in actor state
- Automatic rollback on workflow failure
- Idempotent compensation operations

## Observability

**OpenTelemetry Integration**:
- Spans: `mailbox.claim`, `actor.handle`, `timer.fire`, `outbox.execute`
- Metrics: queue depth, claim latency P95/P99, timer lag, DLQ rate
- Traces exported via OTLP to Collector → Tempo/Jaeger

**Key Metrics for dev namespace**:
- `af_mailbox_depth{namespace="dev", shard_id}`
- `af_schedule_latency_ms{namespace="dev"}` (P95/P99)
- `af_timer_fire_delay_ms{namespace="dev"}` (P95/P99)

## References

- ADR-002: PostgreSQL `SELECT ... FOR UPDATE SKIP LOCKED` for work-stealing
- ADR-003: Kafka ordering/EOS semantics and per-actor keying
- ADR-005: OpenTelemetry (OTLP) observability stack
- Actor model theory: isolation, determinism, location transparency