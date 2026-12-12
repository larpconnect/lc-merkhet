# ADR-0010: Use nginx/nginx-unprivileged Alpine for the Static Web Tier

- Status: Proposed
- Date: 2026-12-11

## Context and Problem Statement

`DESIGN.md` separates the **Static Web Tier** (`web-static`) from the Spring Boot JVM to serve the compiled **LarpSync** SolidJS PWA bundle (`frontend/dist/`) and RFC 9116 `/.well-known/security.txt` behind HAProxy, leaving the choice open between Nginx and Caddy. The older `nginxinc/nginx-unprivileged` Docker Hub namespace has been archived in favor of the official `nginx/nginx-unprivileged` namespace.

## Considered Options

- Official `nginx/nginx-unprivileged:1.30-alpine` image running read-only as non-root UID `101` on port `8080` with explicit SPA fallback, hashed asset caching, `/.well-known/security.txt`, and `/healthz`
- Official `caddy:alpine` image with `auto_https off` and the admin API disabled
- Serving compiled SolidJS assets directly from Spring Boot's embedded Tomcat server inside `:app`

## Decision Outcome

Chosen option: "Official `nginx/nginx-unprivileged:1.30-alpine` image running read-only as non-root UID `101` on port `8080` with explicit SPA fallback, hashed asset caching, `/.well-known/security.txt`, and `/healthz`", because HAProxy already handles edge ingress (so Caddy's automatic HTTPS is redundant here), the official unprivileged Alpine image is minimal with no admin API surface to lock down, operates cleanly under `read_only: true` with tmpfs mounts, and keeps static delivery decoupled from JVM deployments.

### Consequences

- Good, because `web-static` runs unprivileged (`UID 101`) with a minimal attack surface, deterministic `try_files` SPA fallback routing, immutable caching on `/assets/`, and graceful `SIGHUP` reload readiness for Milestone 4 internal mTLS.
- Good, because referencing `nginx/nginx-unprivileged` avoids pulling stale unmaintained images from archived `nginxinc/nginx-unprivileged`.
- Bad, because static container configuration uses `nginx.conf` syntax and requires explicit tmpfs mounts for `/tmp`, `/var/cache/nginx`, and `/var/run` under a read-only root filesystem.
- Follow-up: Add internal mTLS listener termination and reload hooks to `infra/web-static/nginx.conf` in Milestone 4; confirm acceptance during review of `compose-runtime-and-e2e`.
