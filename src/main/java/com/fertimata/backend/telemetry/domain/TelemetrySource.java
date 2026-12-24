package com.fertimata.backend.telemetry.domain;

/** Asal pesan telemetri, untuk audit dan menyaring data uji. */
public enum TelemetrySource {
    /** Dari broker; satu-satunya sumber di produksi. */
    MQTT,
    /** Dari endpoint REST khusus development. */
    DEV_API,
    /** Dari simulator development. */
    SIMULATOR
}
