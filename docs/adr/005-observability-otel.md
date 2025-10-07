# ADR-005: OpenTelemetry (OTLP) with Collector fan-out

- **Status**: Accepted
- **Date**: 2025-10-05
- **Owners**: Observability Lead, Platform

## Context
We need portable, vendor-neutral telemetry for traces/metrics/logs. **OpenTelemetry** provides API/SDKs for Java and a **Collector** that receives **OTLP** then exports to multiple backends (Tempo/Jaeger, Prometheus, Loki, etc.). :contentReference[oaicite:30]{index=30}

## Decision
1. **Instrumentation**: Use **OpenTelemetry Java** (auto-instrumentation agent + minimal manual spans for critical sections). :contentReference[oaicite:31]{index=31}
2. **Protocol**: **OTLP** (HTTP or gRPC) to a central **OTel Collector**; no direct exporter coupling in app. :contentReference[oaicite:32]{index=32}
3. **Backends**:
   - Traces → Tempo/Jaeger
   - Metrics → Prometheus
   - Logs → stdout (JSON) aggregated by Loki/Promtail

## Consequences
- **Pros**: One wire-protocol; backend choice is operational, not code.
- **Cons**: Collector adds a hop; must size it to avoid bottlenecks.

## Alternatives considered
- Client-side vendor SDKs: faster to wire but create lock-in and code changes when switching.

## Operationalization
- **Resource attrs**: `service.name`, `service.version`, `deployment.environment`, `actor.id` (when safe).
- **Sampling**: start with parent-based 10–20% head-based; raise during incidents.
- **Dashboards**: SLO burn, mailbox/timer lag, Kafka consumer lag.

## References
- OpenTelemetry Java docs. :contentReference[oaicite:33]{index=33}
- Collector overview & role. :contentReference[oaicite:34]{index=34}
- OTLP spec & exporter options. :contentReference[oaicite:35]{index=35}
