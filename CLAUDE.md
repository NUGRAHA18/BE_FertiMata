# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

FertiMata backend: Spring Boot 4 (Java 17) for a melon greenhouse. It ingests edge telemetry over MQTT, stores it in PostgreSQL, sends actuator commands with safety interlocks, runs irrigation schedules/fertilization runs, and pushes changes to the PWA over STOMP/WebSocket. Comments, migration notes and user-facing messages are written in Indonesian; keep that style.

## Commands

```bash
cp .env.example .env                       # JWT_SECRET is mandatory (32+ chars); app refuses to start without it
docker compose up -d postgres mosquitto    # local infra
./mvnw spring-boot:run                     # Windows: mvnw.cmd — always runs the `dev` profile (set in pom.xml)
./mvnw test                                # unit tests, no Docker (tests tagged "integration" are excluded)
./mvnw test -Dtest=ActuatorCommandServiceTest            # single class
./mvnw test -Dtest=ActuatorCommandServiceTest#methodName # single method
./mvnw test -Pintegration-tests            # only @Tag("integration") tests; needs Docker (Testcontainers PostgreSQL)
./mvnw -DskipTests package                 # jar
```

- `SPRING_PROFILES_ACTIVE` inside `.env` does NOT select a profile (Spring only reads that name from the real OS environment). `spring-boot:run` is hard-wired to `dev`; the jar/Docker image take the profile from the environment (`jetson` in `deploy/`).
- Dev profile: `MQTT_ENABLED=false` uses `LoopbackMqttPublisher`, `TelemetrySimulator` emits fake telemetry, `/api/dev/**` exists. Bootstrap account `operator` / `dev-operator-password`. Swagger at `/swagger-ui.html` (public only in DEVELOPMENT mode). API contract snapshot: `openapi/fertimata-openapi.json`.
- On the maintainer's Windows machine, native PostgreSQL occupies 5432/5433 and silently shadows a Docker-published port (set `POSTGRES_PORT=55432` AND point `DATABASE_URL` in `.env` at `localhost:55432`) and port 8080 is taken by the Docker backend (smoke-test a local run on another port, e.g. `SERVER_PORT=8090`, and kill the forked `java.exe` afterwards).

## Architecture

Read `docs/architecture-be.md` for the full rationale; the essentials:

- **System position:** PWA ⇄ (REST + STOMP) ⇄ backend ⇄ (MQTT) ⇄ edge agent on a Jetson ⇄ hardware. The frontend never speaks MQTT; the backend never speaks hardware (no Modbus/GPIO here — addresses and relay channels live in the edge agent's `fertimata.yaml`, repo `../EDGE-melonSmart`). Changes to MQTT payloads must be mirrored in the edge agent.
- **Packages** under `com.fertimata.backend` are one per domain (`actuator`, `telemetry`, `irrigation`, `fertilization`, `alert`, `calibration`, `cultivation`, `ai`, `push`, `user`, …). Layering: controllers are thin (never touch repositories, never return entities — always DTOs); all rules and transactions live in services; `mqtt/*` and `websocket/*` are adapters with no rules. Services depend on interfaces (`ActuatorCommandTransport`, `MqttPublisher`, `RealtimeEventPublisher`), not on Spring messaging classes.
- **Inbound telemetry:** Paho adapter → `MqttInboundDispatcher` (routing by topic) → handler (deserialise only) → `TelemetryIngestService` (all rules). Stored twice: raw `telemetry_message` (jsonb) + normalised `sensor_reading` (one row per metric), plus `sensor_reading_hourly` rollups. Sensors are rows, never tables/columns. The simulator and `/api/dev` inject through the same dispatcher path.
- **Outbound commands:** `ActuatorCommandService` = authorise → validate (`actuator.safety` guards: duration, exclusivity, float-switch interlock, device online, backup power…) → record (`ActuatorCommandRecorder`, each step in its own `REQUIRES_NEW` transaction so the audit row survives a failed publish) → publish. SENT ≠ EXECUTED: only the device ack (`…/command/ack`) sets EXECUTED and `actuator.current_state`. Schedulers (`IrrigationScheduleRunner`, `FertilizationRunner`) issue `SYSTEM` commands through the same service so every interlock applies.
- **Topics** come only from `app.mqtt.topics` templates via `MqttTopicResolver`; no topic strings in Java. Device identity comes from the topic, never the payload.
- **Hardware inventory** is `src/main/resources/hardware/fertimata-rev-a.yml` (overridable with `HARDWARE_CATALOG_LOCATION`), synced at startup by `HardwareCatalogSynchronizer`. Sync is create-only: existing rows are edited via API/migrations, not by changing the YAML.
- **Realtime:** STOMP in-memory broker; every event uses the `{event, timestamp, data}` envelope and is mirrored on `/topic/events`. Clients route on `event`, not destination. The JWT goes in the STOMP CONNECT frame (`WebSocketAuthenticationInterceptor`).
- **Security:** JWT (HS256) verified by Spring Security resource-server; refresh tokens. Roles are `OPERATOR > VIEWER` (ADMIN was removed in V23; OPERATOR now manages accounts). Rules are `@PreAuthorize` on endpoints.
- **Schema:** Flyway owns it (`src/main/resources/db/migration`, Hibernate `ddl-auto: validate`). Never edit an applied migration; add the next `V<n>__…sql`.

## Responsibilities shared with other repos

- Dosing amounts, fertilizer mixing logic and growth-phase/EC targets come from the AI team's service (`../ai-code`, read-only — never edit it; the backend adapts to it). The backend executes watering and fertilization runs and computes days-after-transplant (HST). See `ai` and `fertilization` packages and `../documentations/PERBANDINGAN-AI-vs-BE-EDGE.md`.
- No agricultural threshold is hard-coded in the backend; numbers come from configuration, the AI service, or the operator.

## Deployment

`deploy/` holds the Jetson stack (Caddy same-origin proxy: `/api`, `/ws`, `/actuator/health` → backend, rest → frontend; Mosquitto; firewall; VAPID key script). Origins allowed by CORS/WebSocket come from `PUBLIC_ORIGINS` in `deploy/.env` — add new hostnames there rather than hard-coding hosts.

## Status lapangan & pekerjaan tertunda (per 4 Des 2026)

Jetson offline sejak ±29 Nov (pemasangan panel box di lokasi). Saat Jetson online kembali, kerjakan berurutan:

1. **Kirim kode EDGE terbaru ke Jetson** (`origin/main` = `7e4609e`, berisi EDGE PR #9 `tools/uji_relay.sh` dan PR #10 perapian komentar). Jetson tak punya kredensial GitHub: kirim git bundle via SFTP, pull ref `origin/main`.
2. **Uji relay panel (unit 20)**: `sudo systemctl stop fertimata-edge`, lalu `bash tools/uji_relay.sh` dari `~/FertiMata/EDGE_FertiMata`. ON 2 detik per kanal; user menekan Enter per kanal dan mencatat apa yang bergerak (log `~/uji-relay-*.txt`). Trolley di tengah rel, air di jalur pompa siram. Setelah selesai `sudo systemctl start fertimata-edge`.
3. **Cocokkan hasil dengan peta saat ini** (sumber kebenaran = `outputs.*.ch` di `/etc/fertimata/fertimata.yaml`):
   | ch | K | Beban | Status |
   |---|---|---|---|
   | 0 | K1 | pompa siram (SSR) | belum diuji |
   | 1 | K2 | trolley jalan (pin 9 KM1) | ✅ 27 Nov |
   | 2 | K3 | pan kamera (koil+ KM2) | ✅ 27 Nov |
   | 3 | K4 | arah trolley (koil+ KM1) | belum diuji |

   Tim hardware (4 Des): K1 = relay paling **kiri**, dibaca kiri→kanan. Hipotesis: keterangan kabel 27 Nov dihitung dari kanan sehingga K2/K3 tertukar (sudah diperbaiki: BE #22/V27, EDGE #8). Bila benar, **K1/K4 (pompa siram vs arah trolley) juga tertukar**. Kalau terbukti: ubah `/etc` Jetson (buat cadangan `.bak-…`), EDGE PR (config example+dev), BE PR (katalog `fertimata-rev-a.yml` + migrasi V28).
4. **Uji tombol HOME trolley di PWA**: harus menuju sakelar kabel putih-hijau (GPIO line 43). Config HOME/END ditukar 27 Nov 15.24 dan belum diuji ulang.
5. Opsional: `bash tools/uji_relay.sh 21` untuk relay kotak tangki (27 Nov sudah sesuai peta).

Catatan lain: `docs/komisioning.md` lokal di EDGE (gitignored) masih memakai peta relay lama, jadi satu tes pytest (`test_commissioning_relay_table_matches_output_map`) gagal di laptop; perbarui tabelnya. Stash EDGE `sisa-lokal-sebelum-uji-relay` berisi sisa usang dan boleh dibuang.
