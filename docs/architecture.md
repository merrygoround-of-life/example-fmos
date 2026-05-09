# Architecture

PoC backend for an autonomous-vehicle Fleet Monitoring & Operations System (FMOS). Roughly 200 vehicles publish 10 Hz telemetry over MQTT; this service ingests it, keeps a per-vehicle latest snapshot, and pushes live updates to a dashboard.

## Data flow

```
vehicles ──MQTT──▶ mosquitto ──▶ Kafka ──▶ consumer ──▶ WebSocket ──▶ dashboard
                                              └─▶ Redis (latest snapshot per vehicle)
```

- **MQTT bridge** subscribes to mosquitto and produces to Kafka. Decouples ingest from downstream consumers and gives replay/backpressure on the consumer side.
- **Stream consumer** reads telemetry from Kafka and fans out:
  - **Redis** — writes the latest snapshot per vehicle on *every* message. The dashboard reads this on first load.
  - **WebSocket** — broadcasts updates to connected dashboards. Push policy is configurable via `coalesce-window-ms` in `application.yaml`:
    - `0` → passthrough (forward every message).
    - `>0` → per-vehicle coalesce: keep only the latest message per vehicle within the window, flush at the end of each window. Bounds dashboard render load when many vehicles update at 10 Hz.
  - Event-style messages (alarms, e-stop, collisions) bypass coalesce and push immediately so they can never be overwritten within a window.
- **Dashboard API** exposes REST for the initial Redis bootstrap and a WebSocket endpoint for live updates.

The Postgres/JPA dependency is reserved for vehicle **metadata** (model, registration, etc.) and is intentionally outside the ingest path.

## Module layout

Single Gradle module. Code is split by package under `com.plantrue.example.fmos`:

- `bridge` — MQTT subscription + Kafka producer
- `consumer` — Kafka consumer, Redis writer, WS broadcaster (incl. coalesce window)
- `api` — REST + WebSocket endpoints for the dashboard
- `common` — shared DTOs, telemetry/event schema, config

A Gradle multi-module split is deliberately deferred. Promote to it only if deploy boundaries diverge.

## Profiles & local infra

`spring.profiles.default: local` — running with no explicit profile activates `local` and brings the backing services up as Docker containers.

**`application.yaml` is the single source of truth for middleware host/port.** `LocalContainersConfig` injects Spring Boot's built-in `DataSourceProperties`, `KafkaProperties`, `RedisProperties` (auto-bound to `spring.datasource.*` / `spring.kafka.*` / `spring.data.redis.*`) and the project's `MqttProperties` record (`fmos.mqtt.*`), reads the port from each, and pins the container's host port via `setPortBindings("<yamlPort>:<imageDefaultPort>")`. Container internal port stays at the image default (5432/9092/6379/1883); the host-side port is whatever yaml declares, so `localhost:<yamlPort>` is reachable in `local` regardless of what the container internally exposes.

- `local` — `LocalContainersConfig` (`@Configuration @Profile("local")`) declares Testcontainer beans for **Postgres**, **Kafka**, **Redis**, and **Mosquitto**, each with its host port pinned from the corresponding yaml property. `@ServiceConnection` is kept on the first three so Spring Boot's `*ConnectionDetails` still wire JPA / Lettuce / `bootstrap-servers` cleanly (the resolved port now equals the yaml port because of pinning). Port-conflict caveat: if anything else is already listening on the host port, container start fails.
- `stg` / `prd` — `--spring.profiles.active=stg|prd` deactivates `LocalContainersConfig`; no containers are created. `application-stg.yaml` / `application-prd.yaml` override host/credentials for externally managed infra (currently `TBD-*` placeholders). The `MqttProperties` / `KafkaProperties` / `RedisProperties` / `DataSourceProperties` injection points are profile-agnostic — bridge / consumer / api modules can rely on them across all profiles.

**Deviation from canonical Spring Boot 3.5+ pattern.** The canonical placement for Testcontainers is `src/test` + `./gradlew bootTestRun`, isolating containers via test classpath. This project intentionally chooses **profile-based gating in `src/main`** instead — single `bootRun` command, profile decides — at the cost of carrying `testcontainers` + `spring-boot-testcontainers` in the production jar (unused under stg/prd). Acceptable for a PoC; revisit if the deploy artifact needs to slim down.
