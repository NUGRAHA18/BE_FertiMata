package com.fertimata.backend.common.exception;

import java.util.Map;

/** Payload telemetri tidak bisa dipakai. */
public class TelemetryValidationException extends ApiException {

    public TelemetryValidationException(String message) {
        super(ErrorCode.INVALID_TELEMETRY, message);
    }

    public TelemetryValidationException(String message, Map<String, Object> details) {
        super(ErrorCode.INVALID_TELEMETRY, message, details);
    }
}
