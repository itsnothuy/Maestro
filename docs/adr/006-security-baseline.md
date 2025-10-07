# ADR-006: Security Baseline — JWT (admin/API), OIDC (future), and mTLS (service-to-service)

**Status**: Accepted (v0)
**Date**: 2025-10-05
**Owners**: Security Architect, Platform Lead

## 1) Context
The orchestrator exposes an admin/API surface (HTTP) and runs multiple services that communicate internally. We need: (a) a simple admin/API auth now (solo developer, low cost), (b) a path to standards-based identity with minimal rewrites, and (c) defense-in-depth for service-to-service calls.

## 2) Decision
- **Admin/API (now)**: Sign and validate **JWT** access tokens (RS256/ES256/EdDSA) with strict validation (issuer, audience, expiry, not-before), `kid`-based rotation, and no support for `alg=none` or unsigned tokens. Follow OWASP JWT guidance.:contentReference[oaicite:61]{index=61}:contentReference[oaicite:62]{index=62}
- **Identity (near future)**: Adopt **OpenID Connect (OIDC)** for user/CLI/web access via the provider’s discovery endpoint `/.well-known/openid-configuration` and JWKS for key rollover. Tokens and claims per **OIDC Core** on top of **OAuth 2.0**.:contentReference[oaicite:63]{index=63}:contentReference[oaicite:64]{index=64}:contentReference[oaicite:65]{index=65}
- **Service-to-service**: Prefer **mTLS** inside the cluster/mesh and eventually **SPIFFE/SPIRE** for workload identity (short-lived X.509-SVIDs). Enforce with mesh `PeerAuthentication` policies; start PERMISSIVE and move to STRICT by namespace.:contentReference[oaicite:66]{index=66}:contentReference[oaicite:67]{index=67}:contentReference[oaicite:68]{index=68}:contentReference[oaicite:69]{index=69}

## 3) Rationale
- **JWT** is an IETF standard (RFC 7519) widely supported in Java; easy to bootstrap for single-tenant admin APIs.:contentReference[oaicite:70]{index=70}
- **OIDC** provides a well-defined identity layer and discovery (JWKS) so we avoid manual key distribution and align with provider best practices.:contentReference[oaicite:71]{index=71}:contentReference[oaicite:72]{index=72}
- **mTLS + SPIFFE** gives cryptographic workload identity without bearer-token replay risk; short-lived certificates issued per workload via Workload API.:contentReference[oaicite:73]{index=73}:contentReference[oaicite:74]{index=74}

## 4) Detailed requirements

### 4.1 JWT (v0)
- Accept only asymmetric algorithms (RS256/ES256/EdDSA); reject `none`; validate `alg` against allowlist (defense against “alg none” and confusion attacks).:contentReference[oaicite:75]{index=75}
- Mandatory claims: `iss`, `aud`, `exp`, `nbf`, `iat`, and `sub` (user or service). Clock-skew ≤ 2 minutes.
- Rotate signing keys quarterly or on compromise; publish JWKs if self-issuing.
- Authorization via RBAC claims (e.g., `roles`, `permissions`) enforced in the API gateway/service.
- Transport: HTTPS only (per OWASP REST security cheat sheet).:contentReference[oaicite:76]{index=76}

### 4.2 OIDC (upgrade path)
- Discovery: fetch provider metadata (`issuer`, `jwks_uri`, `id_token_signing_alg_values_supported`, endpoints) from `/.well-known/openid-configuration`. Cache with TTL; watch for `kid` changes.:contentReference[oaicite:77]{index=77}:contentReference[oaicite:78]{index=78}
- Validate ID/access tokens per **OIDC Core**; the authorization flows follow **OAuth 2.0**.:contentReference[oaicite:79]{index=79}:contentReference[oaicite:80]{index=80}
- Support common providers (Google, Entra ID, Auth0, Keycloak) using the same discovery mechanism.:contentReference[oaicite:81]{index=81}:contentReference[oaicite:82]{index=82}

### 4.3 mTLS + SPIFFE (service mesh)
- When mesh is enabled, start with **PERMISSIVE** then enforce **STRICT mTLS** using `PeerAuthentication`; scope by namespace before mesh-wide enforcement.:contentReference[oaicite:83]{index=83}:contentReference[oaicite:84]{index=84}
- Use **SPIFFE IDs** for workload identity and **X.509-SVID** short-lived certs; verify peer identities via trust bundle; plan for SPIRE server/agent if needed.:contentReference[oaicite:85]{index=85}:contentReference[oaicite:86]{index=86}
- External egress: pin certificates or use managed mTLS where applicable.

### 4.4 Kubernetes hardening
- Run containers as non-root; apply Pod Security Standards “Restricted” where possible; drop Linux capabilities; read-only root FS.:contentReference[oaicite:87]{index=87}:contentReference[oaicite:88]{index=88}

## 5) Consequences
- Short-term: minimal dependency footprint; secrets limited to a single JWT signing key pair.
- Medium-term: smooth migration to OIDC by swapping issuer to remote IdP and configuring JWKS.
- Long-term: defense in depth with mTLS and workload identity; zero-trust posture within cluster.

## 6) Alternatives considered
- **API keys only** (rejected): weak rotation story; no standard claims.
- **Self-rolled sessions** (rejected): server-side state and scale cost.
- **mTLS only** for user clients (rejected): poor UX; certificate lifecycle overhead.

## Operationalization
- **Key mgmt**: rotate signing keys; cache JWKS with TTL; respect `kid` changes. :contentReference[oaicite:39]{index=39}
- **Transport**: HTTPS/TLS only per OWASP REST guidance. :contentReference[oaicite:40]{index=40}
- **RBAC**: authorize via roles/permissions claims at gateway and in services.
- **Mesh**: incrementally enforce STRICT mTLS; validate peer identities via trust bundle. :contentReference[oaicite:41]{index=41}


## 7) References
- RFC 7519 (JWT).:contentReference[oaicite:89]{index=89}
- OWASP JWT & REST security cheat sheets.:contentReference[oaicite:90]{index=90}:contentReference[oaicite:91]{index=91}
- OIDC Core & Discovery; OAuth 2.0.:contentReference[oaicite:92]{index=92}:contentReference[oaicite:93]{index=93}:contentReference[oaicite:94]{index=94}
- Istio mTLS policies; SPIFFE/SPIRE concepts.:contentReference[oaicite:95]{index=95}:contentReference[oaicite:96]{index=96}:contentReference[oaicite:97]{index=97}:contentReference[oaicite:98]{index=98}
