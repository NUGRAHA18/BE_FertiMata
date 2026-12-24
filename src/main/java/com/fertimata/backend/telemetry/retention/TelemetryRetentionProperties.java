package com.fertimata.backend.telemetry.retention;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** {@code readingsMaxAge} dihitung dari recorded_at; {@code rawMessagesMaxAge} dari received_at. {@code batchSize}
 * kecil supaya
 * tidak mengunci tabel di Jetson; {@code maxBatchesPerRun} membatasi satu putaran. */
@Validated
@ConfigurationProperties(prefix = "app.telemetry.retention")
public record TelemetryRetentionProperties(
        boolean enabled,
        @NotNull Duration readingsMaxAge,
        @NotNull Duration rawMessagesMaxAge,
        @Min(100) int batchSize,
        @Min(1) int maxBatchesPerRun,
        @NotNull Duration interval,
        @NotNull Duration initialDelay) {}
