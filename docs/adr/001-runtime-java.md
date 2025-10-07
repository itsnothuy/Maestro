# ADR-001: Java 21 (now) with a planned fast path to Java 25 LTS

- **Status**: Accepted
- **Date**: 2025-10-05
- **Owners**: Platform Lead, Build/CI Owner

## Context
We need a stable, widely supported Java baseline that integrates well with modern observability, containerization, and concurrency. **JDK 21** is an LTS release with features like **Virtual Threads (JEP 444)** that simplify high-throughput concurrency. **JDK 25** became GA on **September 16, 2025** and is the latest LTS; vendors indicate an overlap window to move from 21→25. :contentReference[oaicite:0]{index=0}

## Decision
1. **Baseline**: Target **Java 21** for CI/build/runtime initially.
2. **Upgrade plan**: Create a “j25-upgrade” branch and validate deps against **JDK 25 LTS**; promote after ITs pass and perf parity is confirmed. Oracle’s roadmap notes an overlap period after 25’s GA. :contentReference[oaicite:1]{index=1}
3. **Concurrency model**: Prefer **virtual threads** for I/O-bound orchestration paths; keep platform threads for CPU-bound pools until benchmarked. :contentReference[oaicite:2]{index=2}

## Consequences
- **Pros**: LTS stability; rich ecosystem support; virtual threads simplify handler and outbox executors; fewer context switches and simpler backpressure. :contentReference[oaicite:3]{index=3}
- **Cons**: Two baselines to validate (21 & 25) during transition; potential plugin incompatibilities on day-1 of JDK 25; require perf re-baseline. :contentReference[oaicite:4]{index=4}

## Alternatives considered
- **Stay on 21 for 12+ months**: defers 25’s performance/security benefits and roadmap alignment.
- **Jump directly to 25**: risks dependency churn during early weeks of GA.

## Operationalization
- **CI**: matrix builds on 21 and 25; fail if 25 deviates in tests or coverage by >2%.
- **Containers**: Jib base image tracks `java21` now; add `java25` profile post-promotion.
- **Benchmarks**: compare mailbox/timer claim latency and GC pause profiles across 21 vs 25.

## References
- JEP 444: Virtual Threads. :contentReference[oaicite:5]{index=5}
- Oracle JDK 21 docs and release notes. :contentReference[oaicite:6]{index=6}
- JDK 25 project page (GA 2025-09-16) & downloads (LTS). :contentReference[oaicite:7]{index=7}
- Oracle Support Roadmap (21→25 overlap). :contentReference[oaicite:8]{index=8}
