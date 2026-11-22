package com.fertimata.backend.irrigation;

import com.fertimata.backend.irrigation.dto.IrrigationModeRequest;
import com.fertimata.backend.irrigation.dto.IrrigationModeResponse;
import com.fertimata.backend.security.auth.CurrentUserProvider;
import com.fertimata.backend.user.Role;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/irrigation/mode")
@Tag(name = "Irrigation schedule")
@SecurityRequirement(name = "bearerAuth")
public class IrrigationModeController {

    private final IrrigationSettingService service;
    private final CurrentUserProvider currentUserProvider;

    public IrrigationModeController(IrrigationSettingService service, CurrentUserProvider currentUserProvider) {
        this.service = service;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping
    @Operation(
            summary = "How the watering time is decided: schedule's own seconds or computed by the AI",
            description = "MANUAL (default) or AI, whether AI can be used right now (aiReady, aiNotReadyCodes) and how "
                    + "many days in a row fertilization was postponed because the AI said no watering is needed.")
    public IrrigationModeResponse mode() {
        return service.current();
    }

    @PutMapping
    @PreAuthorize("hasRole('" + Role.Names.OPERATOR + "')")
    @Operation(
            summary = "Choose the watering duration mode",
            description = "AI: the schedule keeps the clock times, the AI decides how long at each one (its own seconds "
                    + "become the fallback). 409 details.reason AI_NOT_READY (with aiNotReadyCodes) when the AI cannot "
                    + "be used now. MANUAL is always allowed.")
    public IrrigationModeResponse setMode(@Valid @RequestBody IrrigationModeRequest request) {
        return service.update(request.mode(), currentUserProvider.username().orElse(null));
    }
}
