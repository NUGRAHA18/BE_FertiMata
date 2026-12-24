package com.fertimata.backend.actuator.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.Map;

/** Field null tidak diubah. Device dan kode tidak bisa diubah karena dirujuk riwayat perintah.
 * Nonaktifkan aktuator untuk menghentikan pemakaian output yang dicurigai rusak. */
@Schema(name = "ActuatorUpdateRequest")
public record ActuatorUpdateRequest(
        @Size(max = 128) String name,
        @Size(max = 64) String type,
        @Size(max = 255) String description,
        Boolean enabled,
        @PositiveOrZero
                @Schema(description = "New run-time limit in seconds; 0 removes the limit")
                Integer maxRunSeconds,
        @Size(max = 32) @Schema(description = "Replaces the informational hardware binding")
                Map<String, Object> metadata) {}
