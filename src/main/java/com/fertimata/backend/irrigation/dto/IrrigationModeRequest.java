package com.fertimata.backend.irrigation.dto;

import com.fertimata.backend.irrigation.IrrigationSetting;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(name = "IrrigationModeRequest")
public record IrrigationModeRequest(
        @NotNull
                @Schema(
                        description = "MANUAL = watering time from the schedule's own seconds; AI = the AI computes the "
                                + "seconds at each watering time (the schedule's seconds become the fallback)",
                        example = "AI")
                IrrigationSetting.Mode mode) {}
