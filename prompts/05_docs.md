# DOCS PROMPT (README personas, architecture diagrams, runbooks)

## Generate
- `docs/README-platform.md` — platform/infra audience.
- `docs/README-data-ml.md` — data/ML workflows audience.
- `docs/ARCHITECTURE.md` — include mermaid component + sequence for mailbox claim and timer fire.
- `docs/OPERATIONS.md` — runbooks for timer lag, DLQ replay, hot shard.
- Cross-link ADRs, SLOs, Workplan, Risks.

## Must cite (inline)
- SKIP LOCKED semantics (Postgres docs). :contentReference[oaicite:21]{index=21}
- Kafka ordering & EOS. :contentReference[oaicite:22]{index=22}
- OTel Java + Collector. :contentReference[oaicite:23]{index=23}
- Probes semantics. :contentReference[oaicite:24]{index=24}
- Distroless/Jib. :contentReference[oaicite:25]{index=25}
