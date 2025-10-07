# BUILD CORE MODULES (code + tests, controlled)

You are a senior engineer implementing the planned design. Use small, reviewable changes. Add tests and docs with each module.

## Scope (create/update):
- `modules/actor-core`: actor interfaces, dispatcher, retry/jitter policy, side-effect fence.
- `modules/persistence-postgres`: JDBC repos for mailbox/timers/outbox; Flyway SQL; connection pool.
- `modules/messaging-kafka`: producer/consumer with keying by actorId; EOS flag; DLQ.
- `modules/admin-api`: Javalin HTTP: /health, /owners, /workflows/:id/history, /dlq/replay.
- `modules/it-tests`: Postgres + Kafka via Testcontainers; end-to-end smoke.

## Definition of Done (each module)
- Compiles clean; **unit tests** for happy path + one failure path.
- **ITs** where applicable (containers start; claims don’t duplicate; ordering per actor key).
- Logs/traces: span names from `observability/` constants.
- Public APIs javadoc’d; examples in `docs/` if needed.

## Test matrix (initial)
- Mailbox: N=10k msgs across 1k actors; assert zero dup claims; p95 claim < 50ms.
- Kafka: verify per-actor ordering (keys) and that EOS flag toggles transactional producer wiring.
- Timers: schedule 10k; assert fired ≥ 99.5% within 500ms of due under nominal load.
- Crash/resume: kill consumer mid-run; offsets/state consistent on restart.

## Output protocol
- Step 1: Show file tree diff (≤ 12 files this pass). Ask to continue if more.
- Step 2: Emit code + tests.
- Step 3: Print the exact `mvn` commands you ran locally (assume CI runner).
