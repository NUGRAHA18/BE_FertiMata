package com.fertimata.backend.ai;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Pemetaan field form Swagger AI ke metric key sensor untuk {@code GET /api/ai/inputs}.
 * Bacaan lebih tua dari {@code maxAge} dianggap basi (S9: jangan dosing dengan data basi). */
@Validated
@ConfigurationProperties(prefix = "app.ai.inputs")
public record AiInputsProperties(
        @NotNull Duration maxAge, @NotNull Map<String, String> fertilization, @NotNull Map<String, String> irrigation) {}
