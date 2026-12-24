package com.fertimata.backend.mqtt.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;
import java.util.Map;

/** Telemetri masuk; kunci {@code data} dicocokkan dengan sensor terdaftar. {@code deviceId} tidak dipercaya:
 * kode device dari topik yang dipakai, supaya device tidak bisa menulis atas nama device lain. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TelemetryPayload(String deviceId, Instant timestamp, Map<String, Object> data) {}
