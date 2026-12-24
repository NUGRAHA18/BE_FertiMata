package com.fertimata.backend.actuator.safety;

import com.fertimata.backend.actuator.domain.Actuator;
import java.util.Map;

/** Bahan penilaian guard; {@code activating} = perintah ini menyalakan alat menurut konfigurasi. */
public record CommandContext(Actuator actuator, String command, Map<String, Object> parameters, boolean activating) {

    public CommandContext {
        parameters = parameters == null ? Map.of() : parameters;
    }
}
