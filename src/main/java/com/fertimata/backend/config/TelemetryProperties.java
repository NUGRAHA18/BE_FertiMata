package com.fertimata.backend.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** {@code autoRegisterSensors}: metrik baru menjadi sensor nonaktif, datanya tidak dibuang. {@code maxClockSkew}:
 * waktu alat
 * yang terlalu maju diganti waktu server. {@code maxMetricsPerMessage} membatasi payload. */

@ConfigurationProperties(prefix = "app.telemetry")
public record TelemetryProperties(
        boolean autoRegisterSensors, Duration maxClockSkew, int maxMetricsPerMessage) {}
