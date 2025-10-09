# Risks & Mitigations

## Technical Risks

### 1) Hot Actor Skew (Message Distribution)
**Likelihood**: Medium • **Impact**: High  
**Description**: Single actor receives disproportionate message volume, causing partition hotspots and processing delays.  
**Mitigation**: Per-namespace sharding with load monitoring; actor mailbox caps (1k messages); autoscale workers; partition key hashing review.  
**Owner**: Platform Team • **Check Date**: Weekly during load testing

### 2) Timer Storm / Fire Lag Spikes  
**Likelihood**: Medium • **Impact**: Medium  
**Description**: Synchronized timer schedules cause processing spikes and SLO violations.  
**Mitigation**: ±10% jitter on timer schedules; batch fire processing with `SKIP LOCKED`; cap concurrent timer fires per node; adaptive scan intervals.  
**Owner**: Core Dev Team • **Check Date**: Post-deployment monitoring

### 3) Exactly-Once Semantics (EOS) Complexity Creep
**Likelihood**: Medium • **Impact**: Medium  
**Description**: EOS implementation complexity leads to bugs, performance degradation, or operational burden.  
**Mitigation**: Keep EOS behind feature flag (`KAFKA_EOS=true`); default at-least-once + application idempotency; gradual rollout with thorough testing.  
**Owner**: Messaging Team • **Check Date**: Before EOS feature release

### 4) PostgreSQL Vacuum/Index Bloat
**Likelihood**: Medium • **Impact**: Medium  
**Description**: High-churn tables (`actor_mailbox`, `durable_timers`) experience bloat affecting performance.  
**Mitigation**: Tuned autovacuum settings; periodic REINDEX; monitoring bloat ratios; table partitioning by `shard_id` if needed.  
**Owner**: DBA Team • **Check Date**: Monthly vacuum metrics review

### 5) Schema Migration Failures  
**Likelihood**: Low • **Impact**: Medium  
**Description**: Flyway migrations break backward compatibility or fail during deployment.  
**Mitigation**: All migrations backward-compatible; staging environment testing; rollback procedures; blue-green deployment strategy.  
**Owner**: Platform Team • **Check Date**: Before each schema change

### 6) Kafka Consumer Lag / Rebalance Storms
**Likelihood**: Medium • **Impact**: High  
**Description**: Consumer group rebalancing causes processing delays and SLO violations.  
**Mitigation**: Tune `max.poll.interval.ms`, `session.timeout.ms`; consumer lag monitoring; partition count right-sizing; graceful shutdown handling.  
**Owner**: Messaging Team • **Check Date**: Daily lag monitoring

## Operational Risks

### 7) Namespace Isolation Breach
**Likelihood**: Low • **Impact**: High  
**Description**: Cross-namespace data leakage due to incorrect filtering or authorization bypass.  
**Mitigation**: Database-level constraints on `namespace` column; integration tests for isolation; JWT token validation; audit logging of cross-namespace operations.  
**Owner**: Security Team • **Check Date**: Quarterly security review

### 8) Memory Leaks in Long-Running Actors  
**Likelihood**: Medium • **Impact**: Medium  
**Description**: Actor state accumulation without cleanup causes memory pressure and node failures.  
**Mitigation**: Actor state size monitoring; automatic state compaction; heap dump analysis; JVM memory tuning; GC monitoring and alerting.  
**Owner**: Core Dev Team • **Check Date**: Weekly memory metrics review

### 9) Outbox Processing Delays
**Likelihood**: Medium • **Impact**: Medium  
**Description**: Side-effect processing from outbox table falls behind, affecting external system integrations.  
**Mitigation**: Dedicated outbox processors; batched outbox draining; outbox lag monitoring; retry policies for external calls; circuit breakers.  
**Owner**: Integration Team • **Check Date**: Daily outbox metrics review

### 10) Observability Data Volume / Cost
**Likelihood**: Medium • **Impact**: Low  
**Description**: High-cardinality metrics and trace volume leads to storage costs and performance issues.  
**Mitigation**: Sampling strategies for traces; metric aggregation; retention policies; cardinality monitoring; cost budgets and alerts.  
**Owner**: Observability Team • **Check Date**: Monthly cost review

## Organizational Risks

### 11) Developer Onboarding Complexity
**Likelihood**: Medium • **Impact**: Medium  
**Description**: Complex actor model and async patterns slow developer productivity and increase bugs.  
**Mitigation**: Comprehensive SDK documentation; example workflows; IDE tooling; pair programming; actor debugging tools.  
**Owner**: Developer Experience Team • **Check Date**: Quarterly developer survey

### 12) Operational Runbook Gaps
**Likelihood**: High • **Impact**: Medium  
**Description**: Insufficient operational procedures for incident response and system maintenance.  
**Mitigation**: Incident response playbooks; disaster recovery procedures; capacity planning guides; on-call training; regular DR drills.  
**Owner**: SRE Team • **Check Date**: Monthly runbook review

## Risk Assessment Matrix

| Risk ID | Likelihood | Impact | Risk Score | Priority |
|---------|------------|--------|------------|----------|
| 1 | Medium | High | 6 | P1 |
| 6 | Medium | High | 6 | P1 |
| 7 | Low | High | 3 | P2 |
| 2,3,4,8,9,11,12 | Medium | Medium | 4 | P2 |
| 5 | Low | Medium | 2 | P3 |
| 10 | Medium | Low | 2 | P3 |

## Mitigation Tracking

**P1 (Immediate Action Required)**:
- Hot actor monitoring and alerting (Risk #1)
- Kafka consumer lag dashboards and runbooks (Risk #6)

**P2 (Plan and Monitor)**:
- Timer jitter implementation (Risk #2)
- EOS feature flag strategy (Risk #3)
- Namespace isolation testing (Risk #7)

**P3 (Long-term Planning)**:
- Schema migration best practices (Risk #5)
- Observability cost optimization (Risk #10)

## Review Schedule

- **Weekly**: P1 risk metrics and incident correlation
- **Monthly**: All risk status review and mitigation progress
- **Quarterly**: Risk register update and organizational risk assessment
- **Post-Incident**: Risk register update based on RCA findings