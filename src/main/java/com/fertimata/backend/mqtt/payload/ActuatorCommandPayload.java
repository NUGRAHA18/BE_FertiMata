package com.fertimata.backend.mqtt.payload;

import java.time.Instant;
import java.util.Map;

/** Perintah ke alat: kode aktuator dan maksudnya, tanpa detail GPIO/driver. Alat harus membuangnya setelah
 * {@code expiresAt} (mis. tersambung lagi terlambat); null bila TTL tidak diatur. */
public record ActuatorCommandPayload(
        String commandUid,
        String deviceId,
        String actuatorCode,
        String command,
        Map<String, Object> parameters,
        Instant issuedAt,
        Instant expiresAt) {}
