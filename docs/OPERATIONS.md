# Operations Runbook (Day-2)

> Opinionated runbooks for common scenarios. Commands assume `kubectl` context is the target cluster and namespace is `orchestrator`.

## 0) Quick on-call checklist
1. **Is it paging?** Check SLO burn dashboards (1h/6h/72h).:contentReference[oaicite:29]{index=29}
2. **Scope blast radius**: affected tenants/workflows; note start time.
3. **Stabilize traffic**: enable admission control → shed low-priority workflows.
4. **Triage by symptom section below**; capture links and timestamps.
5. **Declare incident** if ≥ page threshold or user impact.

## 1) Health & readiness probes
- **Readiness** gates traffic; if failing, remove from service until deps OK.
- **Liveness** restarts on deadlocks; keep thresholds conservative.
- **Startup** delays liveness/readiness until warm-up finished.:contentReference[oaicite:30]{index=30}:contentReference[oaicite:31]{index=31}
Verify:
```bash
kubectl describe pod <pod> | sed -n '/Liveness:/,/Events/p'
kubectl logs <pod> | tail -n 200

2) Observability quick links

Traces & spans via Tempo/Jaeger (OTLP from services).
OpenTelemetry

Metrics via Prometheus; dashboards in Grafana.

Logs via Loki (Promtail agents ship stdout).
Grafana Labs
Grafana Labs

3) Runbooks by symptom
A) Timer lag (P95 > 250ms; P99 > 1s)

Likely causes: timer density spike; shard under-provisioning; DB I/O contention.
Inspect

# Active timers & lag
kubectl port-forward svc/prometheus 9090 &
open "http://localhost:9090/graph?g0.expr=timer_fire_delay_ms_bucket"


Actions

Scale scheduler workers (HPA step).

Enable jittered backoff for mass retries (reduce thundering herds).

Verify Postgres IOPS (WAL rate, checkpoints). Consider index review.
Exit: lag returns to green for 15m.

B) Hot shard / hot actor

Symptoms: one shard >50% load; frequent actor migrations.
Inspect: shard load histogram; actor_mailbox_depth for top actors.
Actions: temporarily increase shard count; enable actor pinning; throttle per-actor in the scheduler.

C) Retry storms & DLQ growth

Symptoms: sustained retry rate; DLQ topic growing.
Inspect: retry reasons, external dependency health; DLQ headers.
Replay policy: bounded retries with exponential backoff + jitter; DLQ after N tries.
Confluent
Confluent

Replay steps

# Example: mirror DLQ to retry topic after fixing root cause
kafka-consumer-groups --bootstrap-server $KAFKA_BOOTSTRAP --describe --group orchestrator
kafka-reassign-partitions --bootstrap-server $KAFKA_BOOTSTRAP --reassignment-json-file plan.json
# Use a small replayer consumer with max.in.flight=1, idempotence on.


Notes: Kafka DLQ is a regular topic used to quarantine bad records; review headers for error cause, especially with Connect integrations.
Confluent
docs.confluent.io
docs.confluent.io

D) API 5xx spike / availability page

Inspect: error budget burn (1h & 6h); top exceptions; dependency health.
Actions: flip feature flags to degrade gracefully; shed background workflows; roll back last change.

E) Kafka consumer lag rising

Inspect: per-group lag; broker health; partitions skew.
Actions: increase consumer concurrency; rebalance group; check slow handlers.

F) Postgres write tail latency

Inspect: pg_stat_activity, locks, autovacuum; hotspot tables (mailbox, timers).
Actions: add index; adjust autovacuum; partition history tables; verify connection pooling.

G) Node/Pod churn (CrashLoopBackOff)

Inspect: liveness flaps; OOMKilled; probe thresholds.
Actions: increase memory limit; tune GC; adjust startup probe to allow cache warmups.

4) Maintenance procedures
Schema migrations (Flyway)

Dev: auto-migrate on startup.

Stg/Prod: run as CI job; block app startup if pending.

Rollback plan: versioned down migrations; gate larger changes behind feature flags.

Key rotation (JWT / OIDC)

If using OIDC, rely on provider’s JWKS rotation via discovery endpoint /.well-known/openid-configuration (contains jwks_uri, id_token_signing_alg_values_supported).
openid.net
help.akana.com

Cache JWKs with TTL; respect kid; disallow alg=none. See OWASP guidance.
OWASP Cheat Sheet Series
datatracker.ietf.org

Backups & restore

Postgres: nightly base + WAL archiving; test restores quarterly.

Kafka: topic-level retention + snapshotting of configs; document DLQ retention.

5) Security hardening (baseline)

Kubernetes security context: runAsNonRoot: true, drop caps, read-only FS; conform to Pod Security Standards “Restricted” profile.
Kubernetes
Kubernetes

mTLS in mesh (when enabled): enforce strict PeerAuthentication for namespaces/services; migrate gradually from PERMISSIVE.
Istio
Istio
Istio

6) Dashboards you must pin

SLO overview (error budget, burn).
sre.google

Scheduler latency (P95/P99, queue depth).

Retry & DLQ (reasons, reprocess rate).

Timers (active, lag).

Infra (Postgres WAL/checkpoints, Kafka broker health, consumer lag).

7) References

Kubernetes probes and security context.
Kubernetes
Kubernetes
Kubernetes
Kubernetes

OTel Collector & OTLP.
OpenTelemetry
OpenTelemetry

Kafka DLQ patterns and operations.
Confluent
Confluent

Istio mTLS enforcement (for later).
Istio
Istio
Istio