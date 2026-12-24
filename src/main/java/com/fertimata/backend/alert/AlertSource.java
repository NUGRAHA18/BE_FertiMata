package com.fertimata.backend.alert;

/** Bagian sistem yang memunculkan alert. */
public enum AlertSource {
    /** Backend sendiri, mis. pemantauan device. */
    SYSTEM,
    /** Dilaporkan edge. */
    DEVICE,
    /** Aturan otomatis. Belum ada; disiapkan untuk fase 2. */
    AUTOMATION,
    OPERATOR
}
