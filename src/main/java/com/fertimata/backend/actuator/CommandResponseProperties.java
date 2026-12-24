package com.fertimata.backend.actuator;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Batas tunggu ACK alat (kontrak MQTT §4.3); lewat {@code timeout} menjadi NO_RESPONSE.
 * Perintah yang lebih tua dari {@code alertWindow} ditutup tanpa alert supaya tidak membanjiri. */
@Validated
@ConfigurationProperties(prefix = "app.actuator.response")
public record CommandResponseProperties(
        @NotNull Duration timeout, @NotNull Duration checkInterval, @NotNull Duration alertWindow) {}
