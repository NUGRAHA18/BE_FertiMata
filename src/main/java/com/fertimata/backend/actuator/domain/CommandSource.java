package com.fertimata.backend.actuator.domain;

/** Asal perintah aktuator: manual atau otomatis. */
public enum CommandSource {
    /** Operator menekan tombol di PWA. */
    OPERATOR,
    /** Aturan otomatis. Belum ada; disiapkan untuk fase 2. */
    AUTOMATION,
    /** Backend sendiri (jadwal siram, pemupukan, dll.). */
    SYSTEM
}
