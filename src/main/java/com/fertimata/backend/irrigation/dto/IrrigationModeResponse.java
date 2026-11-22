package com.fertimata.backend.irrigation.dto;

import com.fertimata.backend.irrigation.IrrigationSetting;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

@Schema(name = "IrrigationMode")
public record IrrigationModeResponse(
        @Schema(description = "MANUAL (default) or AI") IrrigationSetting.Mode mode,
        @Schema(description = "Can mode AI be used right now: AI service set up and reachable, irrigation inputs fresh")
                boolean aiReady,
        @Schema(
                        description = "Why aiReady is false: AI_NOT_CONFIGURED, AI_UNREACHABLE, INPUTS_NOT_READY; "
                                + "empty when ready",
                        example = "[\"INPUTS_NOT_READY\"]")
                List<String> aiNotReadyCodes,
        @Schema(description = "Last change; null when the mode was never set") Instant updatedAt,
        @Schema(description = "Who changed it; null when never set") String updatedBy,
        @Schema(description = "Days in a row fertilization was postponed because the AI said no watering is needed; 0 if none")
                int fertilizationPostponedDays) {}
