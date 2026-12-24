package com.fertimata.backend.irrigation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** {@code enabled=false} menghentikan siram terjadwal tanpa menghapus jadwalnya. Jadwal terlewat lebih dari
 * {@code grace} dicatat MISSED. */
@Validated
@ConfigurationProperties(prefix = "app.irrigation")
public record IrrigationProperties(
        boolean enabled,
        @NotBlank String actuatorCode,
        @NotNull Duration checkInterval,
        @NotNull Duration grace) {}
