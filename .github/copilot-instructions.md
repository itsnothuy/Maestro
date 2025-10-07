# Copilot Repository Instructions — Actorflow (Java 21 • PostgreSQL • Kafka)

## Mission

Build a minimal, production-minded **actor-based workflow engine** with: deterministic handlers, durable mailbox, durable timers, retries, and failure isolation. Source of truth lives in `docs/` and ADRs in `docs/adr/`.

## Hard constraints

- **Language/Build**: Java 21 (LTS), Maven, JUnit 5.
- **Admin API**: Javalin HTTP (no Spring).
- **Storage**: PostgreSQL for state/mailbox/timers. Use `SELECT … FOR UPDATE SKIP LOCKED` for claims. (See ADR-002.)
- **Messaging**: Kafka. Key by `actorId` for **per-actor ordering**. Default **at-least-once** + idempotency; EOS via **idempotent producer + transactions** behind a feature flag. (ADR-003.)
- **Migrations**: Flyway SQL in `modules/persistence-postgres/src/main/resources/db/migration/`.
- **Observability**: OpenTelemetry (OTLP) → Collector; no vendor SDKs. (ADR-005.)
- **Containers**: Jib plugin; base `gcr.io/distroless/java21-debian12`; run as non-root. (ADR-004.)
- **Kubernetes**: manifests in `k8s/` with startup/readiness/liveness probes.

## House style & gates

- **Formatting**: Spotless + google-java-format (fail CI if dirty).
- **Static analysis**: Checkstyle, PMD, SpotBugs (+ FindSecBugs when added).
- **Coverage**: JaCoCo; floor ≥ 70% line (raise later).
- **Dependencies**: Maven Enforcer `DependencyConvergence`.
- **Security**: OWASP Dependency-Check profile `security-scan`.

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
