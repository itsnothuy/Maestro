# ADR-004: Jib + Distroless images, run as non-root in Kubernetes

- **Status**: Accepted
- **Date**: 2025-10-05
- **Owners**: Platform/DevEx, Security

## Context
We want reproducible container builds in CI **without Dockerfiles** or local daemons, minimal images to reduce attack surface, and hardened **Kubernetes** runtime defaults.

## Decision
1. **Build**: Use **Jib (Maven)** to build/push OCI images **without a Dockerfile or Docker daemon**. :contentReference[oaicite:21]{index=21}
2. **Base image**: **Distroless Java 21** (later Java 25 profile), which ships only runtime deps (no shell/package manager). :contentReference[oaicite:22]{index=22}
3. **Kubernetes security**: run as **non-root**, drop capabilities, read-only root FS; follow **Pod Security Standards** (“Restricted” where feasible). :contentReference[oaicite:23]{index=23}

## Consequences
- **Pros**: Smaller images, fewer CVEs, deterministic builds, simpler CI.
- **Cons**: Debugging requires sidecars or ephemeral debug tools; must provide explicit CA bundles/zone info if needed. :contentReference[oaicite:24]{index=24}

## Alternatives considered
- Dockerfile with Alpine/Debian: more flexibility but higher maintenance and drift risk.

## Operationalization
- **Jib config**: set `user` to non-root UID; add labels and reproducible layers.
- **Probes**: liveness/readiness/startup per Kubernetes guidance; conservative startup for cold caches. :contentReference[oaicite:25]{index=25}
- **SBOM/CVE**: hook into SCA in CI; block on criticals.

## References
- Jib (builds Java containers without Dockerfile/daemon). :contentReference[oaicite:26]{index=26}
- Distroless rationale and characteristics. :contentReference[oaicite:27]{index=27}
- Kubernetes security context & Pod Security Standards. :contentReference[oaicite:28]{index=28}
- Distroless hardening notes (background). :contentReference[oaicite:29]{index=29}
