package com.fertimata.backend.actuator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;

/** Klien hanya mengirim nama perintah dan parameter; pelaku, waktu, dan hasil dicatat backend.
 * TODO(hardware): aturan parameter per jenis perintah; sekarang hanya bentuk dan ukuran yang dicek. */
@Schema(
        name = "ActuatorCommandRequest",
        example = "{\"command\": \"ON\", \"parameters\": {\"durationSeconds\": 60}}")
public record ActuatorCommandRequest(
        @NotBlank
                @Size(max = 64)
                @Schema(description = "Command name understood by the device", example = "ON")
                String command,
        @Size(max = 32, message = "must not contain more than 32 parameters")
                @Schema(description = "Free-form arguments passed through to the device")
                Map<String, Object> parameters) {}
