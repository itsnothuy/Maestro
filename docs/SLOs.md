# Serv## 2) SLIs (precise definitions)
- **Task schedule latency**: time from a task's *ready* state to *started* state (post-dequeue).  
  *Unit*: ms. *Percentiles*: P50/P90/P95/P99. *Namespace*: measured per-namespace (e.g., `dev`).
- **Workflow end-to-end latency**: time from workflow start to terminal state (success/failure/cancel).  
  *Unit*: s. *Percentiles*: P50/P90/P95/P99. *Scope*: includes `af.dev.work` topic processing.
- **Timer fire delay**: observed fire time − scheduled time.  
  *Unit*: ms. *Percentiles*: P95/P99. *Context*: `durable_timers` table with `namespace='dev'`.
- **Availability**: 1 − (5xx API requests / total) for client-visible operations; includes "control" endpoints used by SDK.  
- **Retry success ratio**: (retries that eventually succeed) / (total retries). *Scope*: includes `af.dev.dlq` processing.
- **Actor placement churn**: relocations per hour (steady state), target low.
- **Storage tail latencies**: P95/P99 for Postgres writes (mailbox, timers, snapshots). *Tables*: `actor_mailbox`, `durable_timers` by namespace.
- **Error-budget burn**: consumption rate of remaining budget over the objective window (see §4).jectives (SLOs) and Measurement Plan

## 1) Scope & philosophy
This document defines SLIs, SLOs, and error-budget policy for the **actor-based workflow engine** (control plane + workers + API). We adopt SRE practices: SLOs are product decisions; alerts are tied to error-budget burn; dashboards show budget consumption and headroom.:contentReference[oaicite:0]{index=0}:contentReference[oaicite:1]{index=1}  
We measure with OpenTelemetry (OTLP) from services → OTel Collector → Prometheus/Grafana + Tempo/Jaeger + Loki.:contentReference[oaicite:2]{index=2}:contentReference[oaicite:3]{index=3}:contentReference[oaicite:4]{index=4}

## 2) SLIs (precise definitions)
- **Task schedule latency**: time from a task’s *ready* state to *started* state (post-dequeue).  
  *Unit*: ms. *Percentiles*: P50/P90/P95/P99.
- **Workflow end-to-end latency**: time from workflow start to terminal state (success/failure/cancel).  
  *Unit*: s. *Percentiles*: P50/P90/P95/P99.
- **Timer fire delay**: observed fire time − scheduled time.  
  *Unit*: ms. *Percentiles*: P95/P99.
- **Availability**: 1 − (5xx API requests / total) for client-visible operations; includes “control” endpoints used by SDK.  
- **Retry success ratio**: (retries that eventually succeed) / (total retries).
- **Actor placement churn**: relocations per hour (steady state), target low.
- **Storage tail latencies**: P95/P99 for Postgres writes (mailbox, timers, snapshots).
- **Error-budget burn**: consumption rate of remaining budget over the objective window (see §4).:contentReference[oaicite:5]{index=5}:contentReference[oaicite:6]{index=6}:contentReference[oaicite:7]{index=7}

## 3) Measurement method
- Instrumentations:  
  - Traces: span for enqueue→start (task schedule), child spans for handler, state writes, external calls.  
  - Metrics: histograms (`task_schedule_latency_ms`, `workflow_latency_s`, `timer_fire_delay_ms`) and counters (`api_requests_total{code}`, `retries_total{result}`), gauges (`actor_mailbox_depth`, `actor_ownership`).  
  - Logs: structured JSON to stdout (ingested by Loki/Promtail) with correlation IDs.:contentReference[oaicite:8]{index=8}:contentReference[oaicite:9]{index=9}  
- Transport: OTLP/HTTP or gRPC to Collector; exporters to Prometheus/Tempo/Jaeger.:contentReference[oaicite:10]{index=10}:contentReference[oaicite:11]{index=11}  
- Kubernetes health semantics: readiness = “can serve” (traffic allowed), liveness = “should restart”, startup = “give app time to warm up”. Probes configured per upstream guidance.:contentReference[oaicite:12]{index=12}:contentReference[oaicite:13]{index=13}

## 4) SLO targets (initial v0 for dev/stg; revisit post-pilot)
- **Availability**: ≥ 99.9% monthly (error budget 43m 12s / 30 days).  
- **Task schedule latency**: P95 ≤ 200 ms; P99 ≤ 500 ms at Z=1k concurrent actors.  
- **Workflow end-to-end**: P99 ≤ 60 s for “short” flows; track “long-running” separately.  
- **Timer fire delay**: P95 ≤ 250 ms; P99 ≤ 1 s up to 10k active timers.  
- **Retry success ratio**: ≥ 90% within bounded backoff window.  
- **Resume after crash (RTO)**: ≤ 30 s for shard leader failover.

**Alerting policy (multi-window, multi-burn-rate)**  
Use SRE workbook’s burn-rate method with short/long windows to page only when the error budget is threatened quickly *and* persistently.:contentReference[oaicite:14]{index=14}:contentReference[oaicite:15]{index=15}  
- Page when burn rate ≥ **14.4** over **1h** *and* ≥ **6** over **6h** for 99.9% SLO.  
- Ticket (non-page) when burn rate ≥ **1** over **72h** (slow burn).  
Rationale: this mirrors industry practice and vendor guidance (Datadog, Splunk, Grafana).:contentReference[oaicite:16]{index=16}:contentReference[oaicite:17]{index=17}:contentReference[oaicite:18]{index=18}

## 5) Capacity math & backpressure
- Apply **Little’s Law**: `L = λ * W`. For ready tasks: `concurrency ≈ arrival_rate * schedule_latency`. Keep `schedule_latency` targets by limiting arrivals or increasing worker capacity.:contentReference[oaicite:19]{index=19}  
- Headroom: maintain ≥30% CPU + queue capacity; shed load by deferring low-priority workflows when `actor_mailbox_depth` or `timer_lag` exceed thresholds.

## 6) Data quality and confidence
- Publish P50/P90/P95/P99 with 95% CIs for histograms (prometheus `/summary` or native histograms).  
- Separate **measured data** from **modeled projections** in reports; annotate assumptions.

## 7) Dashboards
- **SLO overview**: error-budget remaining, burn rates (1h/6h/72h), availability by namespace.  
- **Scheduler**: queue depth by namespace (`af_mailbox_depth{namespace="dev"}`), schedule latency histograms, shard hotness.  
- **Timers**: active timers by namespace, fire delay P95/P99 (`af_timer_fire_delay_ms{namespace="dev"}`), drift analysis.  
- **Retries**: attempts by reason and namespace, success ratio, DLQ rates (`af_dlq_messages_total{namespace="dev"}`).  
- **Storage**: Postgres write latency/locks, WAL rate; Kafka lag per consumer group and topic (`af.dev.work` lag monitoring).
- **Dev Namespace Specific**: `af.dev.work` topic throughput, `af.dev.dlq` processing rates, `dev` namespace actor distribution.

## 8) Review cadence
- Weekly: budget health, slow-burn alerts, toil review.  
- Monthly: adjust SLOs, re-baseline after significant changes.  
- After incidents: attribute budget debits to the RCA and update error-budget policy.:contentReference[oaicite:20]{index=20}

## 9) References
- Google SRE workbook (SLOs & error budgets; alerting on burn-rate).:contentReference[oaicite:21]{index=21}:contentReference[oaicite:22]{index=22}:contentReference[oaicite:23]{index=23}  
- Little’s Law (queueing theory).:contentReference[oaicite:24]{index=24}  
- OTLP & Collector (observability).:contentReference[oaicite:25]{index=25}:contentReference[oaicite:26]{index=26}  
- Kubernetes probes semantics.:contentReference[oaicite:27]{index=27}:contentReference[oaicite:28]{index=28}
