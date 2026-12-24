package com.fertimata.backend.mqtt.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;
import java.util.Map;

/** Alert dari edge (mis. arus pompa saat relay mati, float macet). {@code severity} selain INFO, WARNING, CRITICAL
 * disimpan sebagai WARNING; {@code type} teks bebas. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DeviceAlertPayload(
        String type,
        String severity,
        String title,
        String message,
        String sensorCode,
        String actuatorCode,
        Instant timestamp,
        Map<String, Object> metadata) {}
