# Merkhet (`lc-merkhet`) — v1.0 Design Document

* **Codename:** Merkhet
* **Repository:** `lc-merkhet`
* **Java Base Package:** `org.larpconnect.merkhet`
* **License:** Apache 2.0

---

## 1. Overview & Goals

**Merkhet** is an open-source, self-hostable web platform for running live schedules, site info, and safety alerts during weekend larps. Most larp venues (campgrounds, retreat centers, and historic buildings) have weak or missing cell service, and group chats quickly turn into noisy, complex messes.

Our **v1.0 release** is a complete, production-ready platform that matches the ease of event apps like Nextup Events while solving four problems specific to larp:

1. **Clear safety alerts:** Real-world safety warnings (weather holds, medical calls, hazards) are visually separate from game logistics and in-character messages.
2. **Works with intermittent cell service or wifi:** Players can read their full personal schedule, site rules, and venue map in airplane mode, and the app catches up automatically once signal returns.
3. **Real and in-game locations:** Every scheduled event lists both the real-world landmark ("North Pavilion") and the in-character name ("Hall of Petitions"), paired with a saved venue map.
4. **Specialized channels:** Channels for organizers and players to communicate faction, room, or otherwise scoped information. 

### Multi-Studio Model & Target Scale

* **One tenant per studio or production company:** A single Merkhet deployment can host many independent studios at the same time. Each studio gets its own isolated workspace under a path-based URL (`https://host.org/t/{studio-slug}/...`) and owns its own events, rosters, schedules, maps, and broadcasts.
* **Self-serve studio signup (billing later):** Anyone who signs in via OAuth or Magic Link can create a new studio on a public host and become its first owner. Private self-hosters can disable public registration with an environment flag (`ALLOW_PUBLIC_STUDIO_SIGNUP=false`). Billing and paid plans wait for v1.1+, with placeholder plan fields ready in the database so billing plugs in later without rewrites.
* **v1.0 game size:** Built for single games of **4 to 200 people**, with most games falling between **10 and 60 people**. At launch we hope to be able to support up to 50 concurrent games, expanding to several hundred or several thousand concurrent games by the time of the 2.0 launch.
* **v2.0 convention target:** Built to scale up to multi-game conventions like Intercon and Tapestries (**500 to 2,000 people total**) without rewriting the backend.

### What Is In v1.0

* **Fast player join (no account needed):** Players scan a QR code or type a short invite code to load their personal schedule. No passwords and no app store download required.
* **Lost-phone recovery:** Organizers can click **Reset / Reissue QR** for any player to revoke an old device token and issue a fresh invite code mid-weekend.
* **Guided iPhone setup:** Detects when a player opens an invite link inside Discord, Gmail, or Messenger on iOS and guides them to Safari, then displays a 3-step guide to "Add to Home Screen" so push notifications work.
* **3-view Player App (PWA):**
  * **Schedule:** A "Now / Next" card pinned at the top, followed by the player's personal role-filtered agenda.
  * **Alerts:** History of broadcasts separated into `SAFETY`, `OPS`, and `IC` (in-character) channels. Active `SAFETY` alerts stay pinned in a high-contrast banner across every screen.
  * **Info:** Offline reference pages (emergency numbers, safety rules, site FAQs) and a pinch-to-zoom static venue map image.
* **Live updates and push alerts:** Schedule edits, deletions, and announcements arrive immediately over WebSockets while the app is open, and via browser Web Push when the phone is locked.
* **Passwordless Organizer Portal & Studio Signup:** Organizers log in with **OAuth2/OIDC** or **Magic Links** (no passwords), create or switch studios, upload rosters via CSV, generate QR invites, edit schedules, trigger live plot reveals with one click, and send targeted alerts.
* **Standard discovery endpoints:** `.well-known` routes for `security.txt`, WebFinger discovery, and OAuth/OIDC client keys.
* **Full internal encryption (mTLS):** Every container-to-container connection is encrypted and mutually authenticated by Milestone 4.

### What Is Out of Scope for v1.0 (Saved for v1.1 / v2.0)

* Stripe checkout, paid per-event passes, custom studio domains, and PostgreSQL Row-Level Security (RLS) enforcement (though the schema is structured to support all of these later).
* Multi-game convention groupings (v2.0).
* Medical notes, emergency contact vaults, Passkey logins, and sensitive-data audit logs.
* Interactive GPS/vector map pins (v1.0 uses a single static venue map image).
* Automatic shift double-booking warnings, two-way player-to-staff pings, QR check-in scanners, and LarpManager importers.
* Native iOS or Android App Store apps.

---

## 2. Core Rules & Sync Behavior

These six rules govern how data flows so the app stays spoiler-free and reliable in dead zones:

* **Role filtering and spoiler hiding:** Every player in an event has role tags (like `All Players`, `Healers Guild`, or `NPC Shift 2`). Every schedule item has target role tags and an optional reveal time. The server only sends an item to a player when two things are true:
  1. The player has at least one matching role tag.
  2. The item's reveal time has already passed.
  * *Live plot reveals:* Organizers can create hidden plot items with no reveal time set yet. Clicking **Reveal** sets the reveal time to "now" and pushes the item out immediately.
  * *Intentional offline trade-off:* Hidden items are **never** pre-downloaded to the phone (otherwise a player could open browser developer tools and read spoilers in local storage). As a result, a player who stays completely offline past a scheduled reveal time will not see that item until their phone briefly reconnects.
* **Numbered change log, deletes (tombstones), and offline catch-up:** Every schedule add, edit, reveal, delete, role revocation, info-page update, or broadcast appends a row to `event_log` with a per-event sequence number that always counts up (`1, 2, 3, ...`). When an organizer deletes or cancels an item—or removes a role from a player—the log records an explicit **tombstone** (removal marker) so offline phones delete canceled scenes when they catch up. Each phone stores its last applied sequence number locally:
  * If a live WebSocket message arrives with the **exact next number**, apply it immediately.
  * If a message arrives with an **older number**, ignore it (prevents duplicates).
  * If a message **skips a number**, or whenever the WebSocket reconnects or the user switches back to the app, request every change since the last saved number over HTTP.
* **Lost phones and cleared caches:** Invite QR codes are single-use. If a player switches phones or Safari clears cached web storage mid-game, an organizer clicks **Reset / Reissue QR** in the Admin Portal. This immediately revokes the player's old device token and mints a fresh single-use invite code.
* **Fixing phone clock drift:** Phones without cell service can drift off the real time by several minutes. Every sync response includes the server's current clock time. The PWA stores the difference between the server clock and the phone clock so "Starts in 5 minutes" countdowns stay accurate offline.
* **PWA Home Screen launch routing (`start_url`):** Because studios live at `/t/{studio-slug}/...` on a shared domain, the PWA manifest sets `start_url` to `/`, which serves a lightweight Studio Switcher and Join screen. Once a player joins an event, the PWA saves their active studio and event ID in local storage and automatically opens straight to that event's Schedule view whenever they tap the Home Screen icon—while still letting them switch studios if they attend games from two studios on the same host.
* **Strict alert separation:** Every broadcast is tagged `SAFETY`, `OPS`, or `IC`. Active `SAFETY` alerts always render in a fixed, high-contrast warning banner that cannot be styled to look like game fiction.

---

## 3. System Architecture

All traffic enters through a single domain managed by **HAProxy**. Path-based studio URLs (`/t/{studio-slug}/...`) under one domain require only one public HTTPS certificate, avoid wildcard DNS setup for self-hosters, eliminate browser cross-origin (CORS) errors, and keep Service Worker offline caching straightforward inside Docker Compose.

```mermaid
flowchart LR
    subgraph Clients["User Devices"]
        PWA["Player PWA<br/>(SolidJS Offline App)<br/>/ & /t/{studio}/..."]
        Admin["Organizer Browser<br/>(JTE + HTMX Admin)<br/>/login, /studios & /t/{studio}/admin"]
    end

    HAProxy["HAProxy<br/>(Public HTTPS, Routing<br/>& Rate Limits)"]

    subgraph StaticLayer["Static Web Tier"]
        WebStatic["Nginx / Caddy<br/>(Compiled PWA Files &<br/>security.txt)"]
    end

    subgraph AppLayer["Spring Boot App (org.larpconnect.merkhet)"]
        API["REST API, JTE Admin,<br/>Studio Signup & .well-known"]
        WS["WebSocket Server<br/>(Native STOMP)"]
        Workers["Background Workers<br/>(SMTP & Web Push)"]
    end

    subgraph DataLayer["Storage, Messaging & Internal PKI"]
        PG[("PostgreSQL + PostGIS<br/>(Multi-Tenant DB + Flyway)")]
        RMQ[["RabbitMQ<br/>(STOMP Fanout & Queues)"]]
        S3[("SeaweedFS<br/>(Tenant-Scoped S3 Maps)")]
        CA["Internal CA (M4)<br/>(step-ca / Bootstrap)"]
    end

    subgraph External["External Services"]
        OAuth["OAuth / OIDC Providers<br/>(Google, Discord, Keycloak)"]
        SMTP["SMTP Server<br/>(Magic Links)"]
        Push["Browser Push Services<br/>(Apple / Google / Mozilla)"]
    end

    PWA -- "HTTPS + /ws" --> HAProxy
    Admin -- "HTTPS" --> HAProxy

    HAProxy -- "/ & /.well-known/security.txt" --> WebStatic
    HAProxy -- "/login, /studios, /t/*/admin,<br/>/api, /.well-known/*" --> API
    HAProxy -- "/ws (WebSocket upgrade)" --> WS
    HAProxy -- "/media/* (cached)" --> S3

    API -- "Read / Write" --> PG
    API -- "Upload Maps" --> S3
    API -- "Publish Updates & Jobs" --> RMQ
    API -- "OIDC Login" --> OAuth

    WS <-- "STOMP Relay" --> RMQ
    RMQ -- "Pull Jobs" --> Workers

    Workers -- "Send Magic Links" --> SMTP
    Workers -- "Send VAPID Push" --> Push

    CA -. "mTLS Certs (M4)" .-> HAProxy
    CA -. "mTLS Certs (M4)" .-> WebStatic
    CA -. "mTLS Certs (M4)" .-> AppLayer
    CA -. "mTLS Certs (M4)" .-> PG
    CA -. "mTLS Certs (M4)" .-> RMQ
    CA -. "mTLS Certs (M4)" .-> S3
```

> *Note: All container-to-container connections inside the Docker network upgrade to mutual TLS (mTLS) in Milestone 4, backed by the internal Certificate Authority.*

### Technology Stack & Component Roles

* **HAProxy (Front Door):** Terminates public HTTPS, applies stick-table rate limits to login, studio signup, and invite-join routes, enforces long WebSocket timeouts, routes static paths to `web-static`, routes dynamic paths to Spring Boot, and proxies static map files from SeaweedFS under `/media/*` with immutable caching.
* **Nginx or Caddy (`web-static`):** A small, read-only container serving the compiled Player PWA files (`dist/`) and `/.well-known/security.txt`. Keeping static assets out of the JVM keeps backend deploys light and fast.
* **Spring Boot 4.x (`org.larpconnect.merkhet`):** Runs on Java 21+ with Virtual Threads enabled. Handles:
  1. **REST API & `.well-known` handlers:** JSON delta sync, studio management, WebFinger, and OAuth client metadata.
  2. **Organizer Portal & Studio Signup:** Server-rendered HTML using **JTE** (compile-time checked Java templates) and **HTMX** for smooth partial page updates without maintaining a second JavaScript SPA.
  3. **WebSocket Server:** Native RFC 6455 WebSockets with STOMP (no SockJS) connected to RabbitMQ via Spring's STOMP broker relay.
  4. **Background Workers:** RabbitMQ consumers delivering magic-link emails (SMTP) and RFC 8292 VAPID Web Push alerts (supporting iOS 18.4+ Declarative Web Push and standard Service Worker push) with retries and dead-letter queues.
* **PostgreSQL + PostGIS + FlywayDB:** Primary database for global accounts, studios, memberships, events, schedules, tokens, and `event_log`. **FlywayDB** runs versioned SQL migrations on startup. **PostGIS** ships in the database container from day one so interactive spatial maps in v1.1 require no infrastructure swap.
* **RabbitMQ:** Runs with the `rabbitmq_stomp` plugin for multi-node WebSocket fanout and provides durable retry/dead-letter queues for outbound emails and push alerts.
* **SeaweedFS (Default S3 Storage):** Stores venue map images locally under tenant-scoped keys (`tenants/{tenantId}/maps/{sha256}.webp`) via the standard S3 API. Operators can substitute AWS S3, MinIO, or another S3 service through environment variables.
* **Player PWA (`:frontend`):** TypeScript + **SolidJS** + **Vite** + **`vite-plugin-pwa`** (Workbox). Caches app-shell files and venue maps in a Service Worker, stores schedules in IndexedDB via **Dexie.js** (namespaced by `(tenant_id, event_id)`), connects over **`@stomp/stompjs`**, and receives VAPID Web Push directly without needing an Apple or Google developer account.
* **OpenAPI 3.1 & AsyncAPI 3.0:** Source-of-truth contracts defining REST endpoints (`openapi.yaml`) and STOMP messages (`asyncapi.yaml`). Gradle generates matching Java interfaces/records and TypeScript types automatically so client and server cannot drift.
* **Logback & Spring Actuator:** **Logback** (`logstash-logback-encoder`) emits structured JSON logs to `stdout` with request/tenant correlation IDs and automatic token redaction. **Spring Actuator** exposes internal-only liveness and readiness probes checking PostgreSQL, RabbitMQ, and SeaweedFS.
* **Internal CA & Spring Boot SSL Bundles (Milestone 4):** A lightweight internal Certificate Authority (`step-ca` or a bootstrap container) issues internal mTLS certificates. Spring Boot uses **Spring Boot SSL Bundles** (`reload-on-update: true`) to pick up rotated certificates automatically without restarting the JVM.

It should be noted that while in test docker `compose` will be used for all components, in **production** setups, even small production setups, it is assumed that the following will be running outside of compose:

- RabbitMQ
- PostgreSQL
- S3-compatible storage

These may be provided by third-parties (e.g., [CloudAMQP](https://www.cloudamqp.com/), [CloudSQL](https://cloud.google.com/sql), etc) or run yourself as part of a broader deployment, but we will actively discourage running these three via compose.`

---

## 4. Database, Multi-Studio Tenancy & Scaling Guardrails

### Global Users + Studio Memberships

Organizers often run games for one studio and staff weekends for another.

* **Deployment-wide identity tables:** `users`, `user_identities` (OAuth links), and `one_time_tokens` live at the deployment level so one login works across every studio a user belongs to.
* **Studio memberships:** `tenant_memberships` links `(tenant_id, user_id, role)` using roles such as `OWNER`, `ORGANIZER`, and `STAFF`. Self-serve studio signup inserts a `tenants` row and grants the creator `OWNER`.
* **Billing-ready placeholders:** `tenants` includes `plan_tier` (default `FREE`), `billing_status` (default `ACTIVE`), and optional `billing_customer_id`, checked behind an internal `EntitlementService` interface. In v1.0, it applies default limits; in v1.1, Stripe webhooks update those columns without touching scheduling or sync logic.

### Common-Table Inheritance With Composite Keys

* All studio-owned data (`events`, `participants`, `schedule_items`, `event_log`, `push_subscriptions`) uses the **Class Table Inheritance (common-table inheritance)** pattern with **composite primary and foreign keys `(tenant_id, id)`** rather than PostgreSQL's native `INHERITS` keyword.
* A shared parent table (`tenant_entities`) stores common metadata (`tenant_id`, `id`, `entity_type`, `created_at`, `updated_at`), and studio-owned child tables join cleanly on `(tenant_id, id)`.
* *Why:* Portable across SQL engines, enforces tenant isolation on every foreign key at the database level, and leaves the schema ready for PostgreSQL **Row-Level Security (RLS)** later with no table rewrites.

### Ready for v2.0 Conventions (500–2,000 Players)

* **Shared safety broadcast topic:** Convention-wide `SAFETY` alerts publish once to `/topic/tenant.{tenantId}.event.{eventId}.safety` rather than generating 2,000 individual per-user messages.
* **Indexed change log:** `event_log` is indexed by `(tenant_id, event_id, seq_id)` so large post-outage reconnect bursts stay fast.
* **Convention-ready event model:** `events` is kept cleanly self-contained so an optional `conventions` grouping table can sit above it in v2.0 without modifying core schedule tables.

---

## 5. `.well-known` Endpoints

All `.well-known` routes are served on the deployment's primary domain through HAProxy:

* **`/.well-known/security.txt`** *(v1.0 — `web-static`, RFC 9116):* Operator security contact, expiration date, and canonical URL, configurable per host.
* **`/.well-known/webfinger`** *(v1.0 — Spring Boot, RFC 7033):* Returns `application/jrd+json` discovery records (`subject`, `aliases`, `links`) for:
  * **Studios:** `acct:{studio-slug}@{domain}` — links to the studio's public URL (`/t/{studio-slug}`) and future LarpConnect profile relations.
  * **Opt-in organizer handles:** `acct:{public-handle}@{domain}` — only when a user explicitly configures a public handle.
  * **Email privacy rule:** Personal organizer email addresses are **never** accepted or returned by WebFinger; unknown or private queries return `404 Not Found` to prevent email harvesting.
* **`/.well-known/jwks.json`** *(v1.0 — Spring Boot):* Public signing keys for this host, supporting OIDC providers that verify `private_key_jwt` client authentication.
* **`/.well-known/oauth-client-metadata.json`** *(v1.0 optional — Spring Boot):* Public OAuth client metadata for identity providers supporting URL-based client discovery.
* **`/.well-known/assetlinks.json` & `/.well-known/apple-app-site-association`** *(v2.0+ reserved — `web-static`):* Reserved hooks if Play Store wrapping or iOS Universal Links are added later.

> **Note:** Merkhet is an OAuth/OIDC **client**, not an identity provider. It intentionally does **not** host `/.well-known/openid-configuration` in v1.0.

---

## 6. Codebase Structure (Gradle Multi-Module)

Everything lives in one `lc-merkhet` repository built with Gradle (Kotlin DSL) and a centralized `libs.versions.toml` catalog so `./gradlew check` verifies Java and TypeScript together.

---

## 7. Security, Auth & Media Access Policy

Merkhet stores zero passwords. Organizers and players use separate authentication flows matched to their trust boundaries.

* **Organizer Login & Self-Serve Studio Signup (`/login`, `/studios`, `/t/{studio-slug}/admin/*`):**
  * **OAuth2/OIDC:** Configured via environment variables using Authorization Code + PKCE (supporting Google, Discord, Keycloak, Authelia, etc.). External logins bind via `(provider_issuer, provider_subject)` rather than email, preventing account takeover if an email changes. Linking a new OAuth provider requires verified identity. Self-hosters who skip OAuth env vars run purely on magic links.
  * **Magic Links:** Uses Spring Security's `oneTimeTokenLogin()` backed by PostgreSQL (`JdbcOneTimeTokenService` on patched Spring Security 7.0.5+ / Spring Boot 4.1+ to avoid concurrent token reuse bugs). Tokens are SHA-256 hashed, expire in 5–10 minutes, send `Referrer-Policy: no-referrer`, and use a two-step POST confirmation page so email security scanners cannot burn links before the user clicks them.
  * **Sessions & Studio Permissions:** Sessions live in PostgreSQL via Spring Session JDBC (`HttpOnly`, `Secure`, `SameSite=Lax`, CSRF enabled). Every `/t/{studio-slug}/admin/*` route verifies a valid `tenant_memberships` role for that studio.
  * **Self-Serve Abuse Controls:** HAProxy stick-table rate limits, reserved slug blocklist (`admin`, `api`, `ws`, `media`, `login`, `studios`), and `ALLOW_PUBLIC_STUDIO_SIGNUP`.
* **Player Access (`/api/*`, `/ws`):**
  * Redeeming a single-use QR/invite code issues a random opaque device token scoped strictly to `(tenant_id, event_id, participant_id)`, stored hashed in PostgreSQL, auto-expiring 48 hours after event end, and immediately revocable via **Reset / Reissue QR**.
  * Phones pass the device token in the STOMP `CONNECT` header (since browser WebSockets cannot send custom HTTP auth headers during upgrade). The server binds `(tenant_id, event_id, participant_id)` to the session, restricts `SUBSCRIBE` strictly to `/user/queue/deltas` and `/topic/tenant.{tenantId}.event.{eventId}.safety`, and enforces same-origin checks against Cross-Site WebSocket Hijacking (CSWSH).
* **Static Venue Map Access (Intentional Capability URLs):**
  * Map images are served at `/media/tenants/{tenantId}/maps/{sha256}.webp` directly from SeaweedFS through HAProxy with `Cache-Control: public, max-age=31536000, immutable` and no login cookie check.
  * *Why:* These URLs are intentionally **capability URLs**—protected by an unguessable SHA-256 hash rather than session authentication—so mobile browsers and Service Workers can cache maps offline cleanly. Organizers should never embed private personal or medical information inside a map image.
* **Internal Encryption (mTLS — Milestone 4):**
  * Every internal hop (`HAProxy -> app`, `HAProxy -> web-static`, `HAProxy -> SeaweedFS`, `app -> PostgreSQL` with `sslmode=verify-full`, `app -> RabbitMQ` over AMQPS and STOMP-over-TLS, and `app -> SeaweedFS`) uses mutual TLS.
  * Spring Boot reloads updated certificates live using **Spring Boot SSL Bundles** (`reload-on-update: true`). Supporting containers use either native graceful reload hooks (HAProxy/Nginx/Caddy reload, PostgreSQL `SIGHUP`, RabbitMQ TLS reload) or documented bootstrap certificate renewal for simpler self-hosted deployments.

---

## 8. Development Roadmap (4 Milestones to v1.0)

### Milestone 1: Technical Setup & Fundamentals

**Goal:** Stand up a reproducible, containerized skeleton with multi-studio database migrations, healthchecks, structured logging, and build checks before writing feature code.

* Bootstrap the twelve-module Gradle repository (`lc-merkhet`, `org.larpconnect.merkhet`: `build-logic`, `:parent`, `:bom`, `:api`, `:common`, `:domain`, `:persistence`, `:messaging`, `:app`, `:test`, `:integration`, `:frontend`; see [ADR-0002](adr/0002-multi-module-gradle-dag-layout.md)) with `gradle/libs.versions.toml`, formatting/static analysis checks, and OpenAPI/AsyncAPI validation tasks.
* Configure Spring Boot 4.x with Virtual Threads and strict 12-factor environment variables (database, RabbitMQ, S3, SMTP, OAuth/OIDC, VAPID keys, `ALLOW_PUBLIC_STUDIO_SIGNUP`).
* Commit `V1__baseline_schema.sql` in Flyway:
  * Global tables: `users`, `user_identities`, `one_time_tokens`, `tenants` (with `slug`, `display_name`, and billing-ready fields), `tenant_memberships`.
  * Studio-owned tables using composite `(tenant_id, id)` Class Table Inheritance: `tenant_entities`, `events`, `participants`, `schedule_items` (`reveal_at`, `oog_location`, `ic_location`), `event_log` (indexed by `(tenant_id, event_id, seq_id)`), and `push_subscriptions`.
* Configure Logback JSON logging (with request/tenant correlation IDs and secret scrubbing) and internal-only Spring Actuator healthchecks covering PostgreSQL, RabbitMQ, and SeaweedFS.
* Write multi-stage Dockerfiles for `:app` and `web-static`, plus the base `compose.yaml` (`haproxy`, `web-static`, `app`, `postgres` PostGIS image, `rabbitmq` with STOMP enabled, `seaweedfs`, and `mailpit` for local email testing).

**Exit Criteria:** `docker compose up --build` boots cleanly from an empty volume, Flyway applies `V1`, HAProxy passes healthchecks against `app` and `web-static`, Logback outputs valid JSON logs, and `./gradlew check` passes.

---

### Milestone 2: Static API, Multi-Studio Persistence & Organizer CRUD

**Goal:** Implement the complete REST data plane, spoiler-safe delta sync (including delete tombstones), map storage, `.well-known` endpoints, and the Organizer Portal behind a temporary dev auth stub.

* Define REST endpoints in `openapi.yaml` and generate Java interfaces and TypeScript client types:
  * `POST /api/v1/t/{studioSlug}/join` — Trade a single-use QR/invite code for a player session.
  * `GET /api/v1/t/{studioSlug}/events/{eventId}/sync?since={number}` — Return a full snapshot (`since=0`) or ordered delta list (including delete tombstones) filtered by roles and reveal times, plus server clock time, active `SAFETY` alerts, and Info pages.
  * `POST` and `DELETE /api/v1/t/{studioSlug}/events/{eventId}/push-subscriptions` — Save or remove a browser Web Push subscription.
  * `GET /media/tenants/{tenantId}/maps/{sha256}` — Serve capability-URL venue map images from SeaweedFS through HAProxy.
* Implement `.well-known` endpoints (`security.txt` in `web-static`; `webfinger` with strict email privacy, `jwks.json`, and optional `oauth-client-metadata.json` in `:app`).
* Build transactional services so every create, edit, reveal, delete (tombstone), role change, or broadcast updates both entity state and `event_log` in one database transaction, routed through `EntitlementService`.
* Wire SeaweedFS map uploads under `tenants/{tenantId}/maps/{sha256}.webp`.
* Build the JTE + HTMX Organizer Portal:
  * Studio Dashboard & Self-Serve Studio Creator (`/studios`).
  * Per-studio admin views (`/t/{studioSlug}/admin/*`): CSV roster upload + QR invite generator + **Reset / Reissue QR**, Schedule CRUD + one-click **Reveal**, Offline Info Markdown editor + map uploader, and tiered broadcast composer (`SAFETY`, `OPS`, `IC`).
* Write Testcontainers integration tests (PostgreSQL + SeaweedFS) proving spoiler isolation, role filtering, delete tombstones, WebFinger email privacy, and cross-studio isolation.

**Exit Criteria:** Two studios operate independently on one host; Studio A can import an 80-player CSV, edit/delete/reveal schedule items, reissue a lost player's QR code, upload a map, and pass automated tests proving zero spoiler or cross-studio leaks.

---

### Milestone 3: Login, Security, WebSockets API & PWA Frontend

**Goal:** Enable real passwordless authentication, studio authorization, live STOMP WebSockets, VAPID Web Push, and the complete 3-view offline-first Player PWA.

* **Organizer & Studio Security:** Enable OAuth2/OIDC (PKCE + safe `(issuer, subject)` linking) and Magic Link login (PostgreSQL `JdbcOneTimeTokenService`, two-step POST confirmation, RabbitMQ SMTP worker with retry/DLQ). Store admin sessions in PostgreSQL with CSRF enabled. Enforce `tenant_memberships` on `/t/{studioSlug}/admin/*` plus reserved-slug and `ALLOW_PUBLIC_STUDIO_SIGNUP` checks on `/studios`.
* **Player Security:** Finalize single-use QR redemption, 48-hour post-event token expiration, and immediate revocation on **Reset / Reissue QR**.
* **WebSockets API (AsyncAPI + RabbitMQ STOMP):** Define live delta and safety envelopes in `asyncapi.yaml` with codegen, enable Spring's STOMP broker relay to RabbitMQ (`port 61613`, 15-second heartbeats, same-origin checks), validate device tokens on `CONNECT`, lock `SUBSCRIBE` to `/user/queue/deltas` and `/topic/tenant.{tenantId}.event.{eventId}.safety`, and publish post-commit updates and tombstones automatically.
* **VAPID Web Push Worker:** Build the RabbitMQ push consumer sending tiered alerts (Declarative Web Push + Service Worker fallback), retrying temporary failures, and pruning expired subscriptions (`410 Gone`).
* **Player PWA (packaged in `web-static`):**
  * Implement `/` (`start_url`) Studio Switcher + auto-redirect to the saved active `(tenant_id, event_id)`, QR/short-code onboarding, iOS in-app browser warning (escaping Discord/Gmail/Messenger to Safari), and the 3-step Safari "Add to Home Screen" guide.
  * Wire Workbox app-shell and `/media/*` map caching, Dexie.js local storage namespaced by `(tenant_id, event_id)`, `navigator.storage.persist()`, server clock-drift adjustment, and automatic `/sync` catch-up (applying creates, edits, and delete tombstones) on STOMP `onConnect` and browser `visibilitychange`.
  * Build the 3 views (**Schedule** with pinned Now/Next, **Alerts**, and **Info** with zoomable map) under the persistent high-contrast `SAFETY` banner.

**Exit Criteria:** A new organizer signs up via OAuth or magic link, creates a studio, imports a roster, and triggers a live reveal, schedule cancelation, and `SAFETY` alert; connected phones update in under 2 seconds, and an airplane-mode phone stays usable and reconciles cleanly (including removing the canceled item) on reconnect.

---

### Milestone 4: Hardening & v1.0 Release Preparation

**Goal:** Lock down 6-hop internal mTLS, harden HAProxy and multi-studio boundaries, test real phones under campground conditions, validate greenfield self-hosting, and complete a live playtest before tagging `v1.0.0`.

* **Inter-Process mTLS:**
  * Add the internal Certificate Authority (`step-ca` or bootstrap container) to `compose.yaml`.
  * Enforce mTLS across all six internal hops, wiring **Spring Boot SSL Bundles** (`reload-on-update: true`) for live JVM cert reload and configuring graceful reload/renewal hooks for HAProxy, `web-static`, PostgreSQL, RabbitMQ, and SeaweedFS.
* **HAProxy, Isolation & Log Hardening:**
  * Configure `/ws` (`timeout tunnel 1h`, HTTP/1.1 upgrade), stick-table rate limits on magic links, studio creation, and `/join`, strict CSP and HSTS headers, and immutable caching on `/media/*`.
  * Run a cross-studio security audit verifying REST/WebSocket tenant isolation, intentional capability-URL behavior on `/media/*`, WebFinger email privacy, and zero tokens or secrets in Logback JSON logs.
* **Real-Device, Load & Fault Testing:**
  * Test on physical iOS (Home Screen standalone PWA installed via Safari) and physical Android devices: airplane-mode reloads, Home Screen launch redirect, multi-studio switching, **Reset / Reissue QR** recovery, Web Push delivery, and notification deep-links.
  * Simulate 200 phones reconnecting simultaneously after a `SAFETY` broadcast (verifying randomized client reconnect jitter and RabbitMQ prefetch stability).
  * Restart `app`, `rabbitmq`, and `postgres` mid-stream to verify clean recovery with zero lost deltas.
* **Self-Hosting Release Package & Dogfood Playtest:**
  * Publish versioned Apache 2.0 Docker images, production `compose.yaml`, `.env.example`, tuned `haproxy.cfg`, and concise operator docs (VAPID keys, SMTP, OAuth env vars, `security.txt`, public vs. private studio signup, mTLS setup, and Postgres/SeaweedFS backup/restore).
  * Testing and hardening with external providers for RabbitMQ, S3, and PostgreSQL.
  * Complete a clean greenfield install on a fresh VPS using only the docs, dogfood at a real 10-to-60-player game, fix any real-world bugs found, and tag `v1.0.0`.

**Exit Criteria:** A fresh self-hosted install with full internal mTLS completes in under 30 minutes using only the docs, cross-studio security audits pass, the 200-phone reconnect test drops zero updates, and the live playtest achieves 100% safety-alert delivery.

---

## 9. Quick Technical Glossary

* **Capability URL:** A web address protected by an unguessable secret token or hash (like a SHA-256 checksum) instead of a login cookie, making it safe to cache publicly while preventing strangers from guessing the path.
* **Declarative Web Push (VAPID):** A standard Web Push format (RFC 8292 + RFC 8030) that lets iOS 18.4+ Home Screen apps display notifications directly without waking background JavaScript, signed directly by our server with no Apple/Google app-store keys.
* **HTTP `410 Gone`:** The status code a browser push service returns when a player uninstalled the PWA or revoked notification permission, telling our push worker to delete that subscription.
* **mTLS (Mutual TLS):** Encrypted network traffic where *both* the client and server present certificates to prove their identity—not just the server.
* **PKCE (Proof Key for Code Exchange):** A standard OAuth2 security extension that prevents attackers from intercepting and reusing an authorization code during login.
* **RFC 6455 & STOMP:** RFC 6455 is the standard browser WebSocket protocol; STOMP is a simple text-based messaging protocol layered on top of WebSockets for subscribing to topics and routing messages through RabbitMQ.
* **Stick-Table:** An in-memory tracking table inside HAProxy used to count requests per IP address (or hash) and block brute-force or spam spikes.
* **Tombstone:** A small "this item was deleted" record written to the change log so offline devices know to remove a canceled schedule item when they sync back up.
* **WebFinger (RFC 7033):** A standard `/.well-known/webfinger` lookup endpoint that maps `acct:name@domain` handles to public profile links in JSON format.
