# FertiMata — Backend

Versi 1.0.0 · Lisensi MIT

> Backend for a melon greenhouse: stores MQTT telemetry, sends actuator commands with safety interlocks, and runs irrigation and fertilization schedules.

Backend Spring Boot untuk greenhouse melon: menerima telemetri dari edge lewat MQTT, menyimpan ke PostgreSQL,
mengirim perintah aktuator dengan aturan keselamatan, jadwal siram, kalibrasi, dan meneruskan perubahan ke PWA lewat WebSocket.

```
PWA ──REST/STOMP──► Spring Boot ──MQTT──► edge (Jetson) ──► hardware
                         │
                         ▼ PostgreSQL
```

Java 17 · Spring Boot 4 · JPA + Flyway · Spring Integration MQTT · STOMP · JWT · Testcontainers.

## Menjalankan

```bash
cp .env.example .env          # isi JWT_SECRET (wajib, 32+ karakter: openssl rand -base64 48)
docker compose up --build     # postgres + mosquitto + backend
# atau lokal:
docker compose up -d postgres mosquitto
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev    # Windows: mvnw.cmd
```

Profil `dev` + `MQTT_ENABLED=false` jalan tanpa broker dan hardware. Akun pertama dari `BOOTSTRAP_OPERATOR_*`
(dev: `operator` / `dev-operator-password`). Swagger UI: http://localhost:8080/swagger-ui.html. Kontrak API: `openapi/`.

## Test

```bash
./mvnw test                        # unit, tanpa Docker
./mvnw test -Pintegration-tests    # integrasi, butuh Docker
```

## Struktur

`src/main/java/com/fertimata/backend/`: satu package per domain (`actuator`, `telemetry`, `mqtt`, `irrigation`,
`calibration`, `cultivation`, `alert`, `push`, …). Controller tipis, aturan di service, MQTT di balik interface.
Deploy Jetson: `deploy/` (Caddy, compose, Mosquitto).

Mosquitto bawaan menerima akses anonim; di luar laptop pakai kredensial & TLS (`MQTT_USERNAME`, `MQTT_PASSWORD`).

## Sistem FertiMata

| Bagian | Repo |
|---|---|
| Frontend (PWA) | [FE_FertiMata](https://github.com/NUGRAHA18/FE_FertiMata) |
| Backend, pemilik kontrak MQTT | [BE_FertiMata](https://github.com/NUGRAHA18/BE_FertiMata) |
| Edge agent (Jetson) | [EDGE_FertiMata](https://github.com/NUGRAHA18/EDGE_FertiMata) |
| Layanan AI (tim AI) | [Fertigation_Service](https://github.com/Smart-Irrigation-Melon/Fertigation_Service) |

Pakai versi yang sama (tag `v1.0.0`) untuk FE, BE, dan EDGE. Layanan AI dikelola terpisah oleh tim AI dan tidak termasuk lisensi repo ini.

## Tim

| Peran | Nama |
|---|---|
| Ketua | Prof. Dr. Ir. Shofwatul 'Uyun, S.T., M.Kom., IPM., ASEAN Eng. |
| Hardware | Radipta Basri Wijaya |
| Software | Agung Nugraha |
| AI | Moh Nurmanudin Choirunnizam |
| AI | Gahyaka Ararya Fairuz Rakha Febrila Putra |
| Dokumentasi | Zahra Zakila Anindha Rahmanti |

## Sitasi dan lisensi

Cara mengutip ada di [CITATION.cff](CITATION.cff). Kode berlisensi [MIT](LICENSE).
