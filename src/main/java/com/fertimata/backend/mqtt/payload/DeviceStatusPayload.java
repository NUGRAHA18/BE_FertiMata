package com.fertimata.backend.mqtt.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;
import java.util.Map;

/** Status/heartbeat. {@code actuators}: state laporan alat, bukan tebakan dari perintah.
 * {@code powerSource} (MAINS/BATTERY): di Rev A ditentukan edge dari PZEM-016. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DeviceStatusPayload(
        String deviceId,
        Instant timestamp,
        String status,
        Map<String, String> actuators,
        String powerSource,
        Map<String, Object> metadata) {}
