# Work Plan - Actor-based Workflow Engine

## Module Breakdown

**Seven-module Maven structure** under `modules/`:

1. **actor-core** - Core interfaces (`Actor<M>`, lifecycle management)
2. **persistence-postgres** - Mailbox/timer claims, state persistence, Flyway migrations  
3. **messaging-kafka** - Producer/consumer for `af.<namespace>.work` topics
4. **admin-api** - Javalin HTTP endpoints for actor management and observability
5. **sdk-java** - Developer SDK with `Workflow<M>` DSL
6. **observability** - OpenTelemetry instrumentation and metrics
7. **it-tests** - Integration tests with Testcontainers (Postgres + Kafka)

## Milestones (M0-M2)

### M0 (Week 1): Foundation & CI
**Goal**: Green CI pipeline with basic infrastructure

**Deliverables**:
- All module stubs with `pom.xml` and package structure
- Flyway V1 migration: core tables (`actor_mailbox`, `durable_timers`, `actor_snapshot`)
- Jib container build configuration (distroless Java 21, non-root user)
- GitHub Actions CI: format (Spotless), static analysis (PMD, Checkstyle), basic tests
- Admin API `/health` endpoint responding 200 OK
- K8s manifests in `k8s/` directory with `dev` namespace configuration

**Dev Namespace Setup**:
- Kafka topics: `af.dev.work`, `af.dev.dlq`, `af.dev.outbox` 
- PostgreSQL schema with `namespace='dev'` rows
- Environment configuration for local development

**Acceptance Criteria**:
- `make verify` passes (build, format, analysis, tests)
- `make image` produces runnable container
- Health check accessible at `http://localhost:8080/health`

### M1 (Weeks 2-3): Core Actor Processing
**Goal**: End-to-end message processing for `af.dev.work` topic

**Deliverables**:
- PostgreSQL claim algorithm: `SELECT ... FOR UPDATE SKIP LOCKED` implementation
- Kafka consumer for `af.dev.work` with `dev:actorId` keying
- Actor message dispatch and state persistence
- Basic timer scheduling and firing
- OpenTelemetry spans: `mailbox.claim`, `actor.handle`, `timer.fire`
- Integration tests with Testcontainers (Postgres + Kafka)

**Key Components**:
```java
// actor-core module
public interface Actor<M> {
  String id();
  CompletableFuture<Void> onMessage(M msg, Instant enqueuedAt);
}

// messaging-kafka module  
KafkaConsumer<String, byte[]> consumer; // key="dev:actorId"
```

**Test Scenarios**:
- Message consumption from `af.dev.work` 
- Actor state persistence and retrieval
- Timer scheduling and execution
- Basic observability trace collection

**Acceptance Criteria**:
- Process 1k messages end-to-end without duplicates
- Actor state correctly persisted and retrieved
- Timers fire within 500ms of scheduled time
- Integration tests pass consistently

### M2 (Weeks 4-5): Production Readiness
**Goal**: Retry/backoff, DLQ, crash recovery, observability

**Deliverables**:
- Exponential backoff with jitter for failed messages
- DLQ flow: failed messages → `af.dev.dlq` with metadata
- Crash/resume integration tests (kill consumer mid-processing)
- Outbox pattern implementation for side-effects
- Prometheus metrics export and Grafana dashboards
- SLO monitoring and alerting setup

**Resilience Features**:
- Retry policy: 5 attempts, exponential backoff, 300s cap
- DLQ processing with error classification and replay capability
- Graceful shutdown with message processing completion
- Poison message detection and isolation

**Observability Stack**:
- OpenTelemetry → Collector → Prometheus/Grafana + Tempo
- Key metrics: queue depth, schedule latency P95/P99, timer lag
- Dashboards for `dev` namespace monitoring

**Acceptance Criteria**:
- Chaos test: kill consumer during processing, recovery < 5s, no duplicate outputs
- DLQ replay: manually poison message → DLQ → fix → successful replay  
- SLO dashboards show real-time performance against targets
- End-to-end latency P99 < 5s for typical workflows

## Definition of Done (All Milestones)

**Quality Gates**:
- `make verify` passes: format (Spotless + google-java-format), static analysis (PMD, Checkstyle, SpotBugs), coverage ≥ 70%
- Integration tests pass with Testcontainers
- Security scan clean (OWASP Dependency Check)

**Documentation**:
- ADR updated for any architectural changes
- CHANGELOG entry for milestone completion
- Code comments on complex algorithms (claim logic, retry policy)

**Observability**:
- OpenTelemetry spans for new code paths
- Prometheus metrics for performance monitoring  
- Structured logs with correlation IDs

**Deployment**:
- K8s manifests tested in `dev` namespace
- Container security: non-root user (UID 10001), distroless base
- Health probes configured (startup, readiness, liveness)

## Test Matrix & Performance Targets

### Unit Tests
- Actor message handling logic
- PostgreSQL claim algorithm correctness
- Kafka producer/consumer configuration
- Timer scheduling and persistence

### Integration Tests (Testcontainers)

**Mailbox Processing**:
- Volume: 10k messages across 100 actors
- Target: Zero duplicates, P95 claim latency < 50ms
- Chaos: Kill consumer mid-batch, verify resumption

**Kafka Ordering**:
- Scenario: Send 1k messages per actor across 10 actors  
- Verify: Per-actor ordering preserved, EOS toggle functional
- Topic: `af.dev.work` with partition assignment validation

**Timer Performance**:
- Volume: 10k timers scheduled over 2 minutes
- Target: ≥99.5% fire on-time within 500ms lag
- Edge cases: Timer storms, node failures, clock drift

**Chaos Engineering**:
- Consumer crash mid-processing → recovery < 5s
- Database connection loss → graceful retry and recovery
- Kafka broker failure → consumer rebalance and resume

### Load Testing (Post-M2)
- Sustained throughput: 1k messages/second per node
- Actor concurrency: 1k active actors per node
- Timer density: 10k active timers per node
- Latency targets: P95 schedule < 250ms, P99 end-to-end < 5s

## Development Environment

**Local Setup**:
```bash
# Start infrastructure
docker-compose up -d postgres kafka

# Run tests
make verify              # Full quality gates
make test               # Unit tests only  
make it                 # Integration tests with Testcontainers

# Build and run
make image              # Jib container build
make run                # Start admin API on port 8080
```

**Dev Namespace Configuration**:
- Kafka bootstrap: `localhost:9092`
- PostgreSQL: `localhost:5432/actorflow`
- Namespace: `dev` (isolated from other environments)
- Topics: `af.dev.work`, `af.dev.dlq`, `af.dev.outbox`

## Risk Mitigation (Key Items)

**Technical Risks**:
- Hot actor skew → per-namespace sharding, queue caps
- Timer lag spikes → batch scans with jitter, concurrent fire limits
- EOS complexity → keep behind feature flag, default at-least-once

**Operational Risks**:
- Schema migrations → Flyway backward compatibility
- Vacuum/index bloat → tuned autovacuum, monitoring
- Kafka consumer lag → partition rebalancing, scale-out

## Success Metrics

**Milestone Completion**:
- M0: CI green, basic health checks, container builds
- M1: End-to-end message processing, basic observability  
- M2: Production-ready resilience, monitoring, chaos testing

**Performance Benchmarks**:
- Throughput: 1k messages/second sustained per node
- Latency: P95 schedule < 250ms, P99 end-to-end < 5s
- Reliability: 99.9% availability, <5s recovery from failures

**Development Velocity**:
- Clear module boundaries enable parallel development
- Integration tests provide confidence for rapid iteration
- Observability enables data-driven optimization decisions