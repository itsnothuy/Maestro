# Risks & Mitigations

1) **Hot actor skew**  
Likelihood: M • Impact: H  
Mitigation: per-namespace sharding, queue caps, autoscale workers.

2) **Timer storms / lag spikes**  
L: M • I: M  
Mitigation: jitter, batch scans with SKIP LOCKED, cap concurrent fires.

3) **EOS complexity creep**  
L: M • I: M  
Mitigation: keep EOS behind flag; default at-least-once + idempotency.

4) **Vacuum/Index bloat**  
L: M • I: M  
Mitigation: tuned autovacuum; periodic compaction jobs.

5) **Schema drift**  
L: L • I: M  
Mitigation: Flyway versioning; backward-compatible migrations.

(…add more as you learn)