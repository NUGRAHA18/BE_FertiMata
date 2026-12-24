package com.fertimata.backend.telemetry.domain;

/** Hasil ingest satu pesan. */
public enum TelemetryStatus {
    /** Semua metrik tersimpan. */
    ACCEPTED,
    /** Ada metrik yang tidak tersimpan (sensor tak dikenal atau nonaktif). */
    PARTIALLY_ACCEPTED,
    /** Tidak ada metrik tersimpan; payload tetap disimpan untuk diperiksa. */
    REJECTED
}
