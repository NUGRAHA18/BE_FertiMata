package com.fertimata.backend.sensor;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import java.util.Map;

/** Field null tidak diubah. Device, kode, dan metric key tidak bisa diganti. */
@Schema(name = "SensorUpdateRequest")
public record SensorUpdateRequest(
        @Size(max = 128) String name,
        @Size(max = 64) String type,
        @Size(max = 32) String unit,
        @Size(max = 255) String description,
        Boolean enabled,
        @Size(max = 32) @Schema(description = "Replaces the informational hardware binding") Map<String, Object> metadata) {}
