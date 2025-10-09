# Copilot Repository Instructions — Actorflow (Java 21 • PostgreSQL • Kafka)

## Mission

Build a minimal, production-minded **actor-based workflow engine** with: deterministic handlers, durable mailbox, durable timers, retries, and failure isolation. Source of truth lives in `docs/` and ADRs in `docs/adr/`.

## Architecture patterns

- **Multi-module Maven**: 7 modules under `modules/` (actor-core, persistence-postgres, messaging-kafka, admin-api, sdk-java, observability, it-tests).
- **Actor model**: Pure handlers (`Actor<M>` interface) + outbox pattern for side-effects. See `modules/actor-core/src/main/java/dev/actorflow/core/Actor.java`.
- **PostgreSQL work-stealing**: `SELECT … FOR UPDATE SKIP LOCKED` pattern in `modules/persistence-postgres/`. Schema: `actor_mailbox`, `durable_timers`, `actor_snapshot`, `actor_events`, `outbox`.
- **Kafka ordering**: Key by `namespace:actorId` for per-actor order. Topics: `af.<ns>.work`, `af.<ns>.dlq`, `af.<ns>.outbox`.

## Hard constraints

- **Language/Build**: Java 21 (LTS), Maven, JUnit 5.
- **Admin API**: Javalin HTTP (no Spring).
- **Storage**: PostgreSQL for state/mailbox/timers. Use `SELECT … FOR UPDATE SKIP LOCKED` for claims. (See ADR-002.)
- **Messaging**: Kafka. Key by `actorId` for **per-actor ordering**. Default **at-least-once** + idempotency; EOS via **idempotent producer + transactions** behind a feature flag. (ADR-003.)
- **Migrations**: Flyway SQL in `modules/persistence-postgres/src/main/resources/db/migration/`.
- **Observability**: OpenTelemetry (OTLP) → Collector; no vendor SDKs. (ADR-005.)
- **Containers**: Jib plugin; base `gcr.io/distroless/java21-debian12`; run as non-root. (ADR-004.)
- **Kubernetes**: manifests in `k8s/` with startup/readiness/liveness probes.

## Development workflows

- **Build/test**: `make verify` → full gates + ITs (Testcontainers for Postgres/Kafka)
- **Format**: `make tidy` → Spotless + google-java-format
- **Unit tests**: `make test` → skip integration tests
- **Integration tests**: `make it` → Testcontainers with real Postgres/Kafka
- **Container**: `make image` → Jib build (no Docker daemon)
- **Deploy**: `kubectl apply -f k8s/` → non-root, with probes
- **Local run**: `make run` → starts admin API on port 8080

## Code patterns & conventions

- **Pure handlers**: Actor implementations must be deterministic, no I/O. Side-effects via outbox pattern.
- **Naming**: Package `dev.actorflow.*`, interfaces end with clear contracts (`Actor<M>`, `Workflow<M>`).
- **SQL migrations**: Sequential `V{n}__description.sql` in `modules/persistence-postgres/src/main/resources/db/migration/`.
- **Batch claiming**: CTE + `FOR UPDATE SKIP LOCKED` + `LIMIT` for mailbox/timer processing.
- **Kafka topics**: `af.<namespace>.{work|dlq|outbox}` pattern with retention 24-72h.
- **Observability**: Spans for `mailbox.claim`, `actor.handle`, `timer.fire`; metrics for queue depth, latency p95/p99.

## Quality gates

- **Formatting**: Spotless + google-java-format (fail CI if dirty)
- **Static analysis**: Checkstyle, PMD, SpotBugs (+ FindSecBugs when added)
- **Coverage**: JaCoCo; floor ≥ 70% line (raise later)
- **Dependencies**: Maven Enforcer `DependencyConvergence`
- **Security**: OWASP Dependency-Check profile `security-scan`

## File-creation rules (very important)

- Only write under: `modules/*`, `docs/*`, `k8s/*`, `.github/*`, `prompts/*`, `env/*`.
- Before creating **>10 files** or any new **top-level module**, **print a tree diff** and **ask to continue**.
- Always create tests/doc blocks alongside new code.

## Determinism & side-effects

- Workflow handlers are **pure**: no network I/O. Emit effects to an **outbox** with idempotency keys; perform external calls in an executor that reads from the outbox and records completions.

## Test & run commands

- `./mvnw -q -B verify` → full gates + ITs (Testcontainers for Postgres/Kafka).
- `./mvnw -q -B -DskipTests jib:dockerBuild` → local OCI image (no Dockerfile).
- `kubectl apply -f k8s/` → deploy (non-root, probes).

## What to do when uncertain

- Prefer the ADRs and `docs/ARCHITECTURE.md`. If unspecified, propose alternatives but default to the ADR choices.
