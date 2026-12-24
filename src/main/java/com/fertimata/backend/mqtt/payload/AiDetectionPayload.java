package com.fertimata.backend.mqtt.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

/** Hasil vision. TODO(AI): kontrak belum disepakati; field tambahan masuk {@code
 * metadata}. Rev A: {@code scores} per label,
 * {@code captureId} mengelompokkan potongan satu foto, {@code panDirection} TIMUR/BARAT. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AiDetectionPayload(
        String deviceId,
        Instant detectedAt,
        String detectionType,
        String label,
        BigDecimal confidence,
        String imageUrl,
        String plantCode,
        Map<String, BigDecimal> scores,
        String stationCode,
        String panDirection,
        String captureId,
        Map<String, Object> metadata) {}
