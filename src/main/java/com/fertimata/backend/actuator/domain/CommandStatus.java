package com.fertimata.backend.actuator.domain;

/** Tahap perintah. SENT hanya berarti diterima broker; {@link #EXECUTED} butuh ACK alat. */
public enum CommandStatus {
    /** Tersimpan, belum dikirim ke broker. */
    PENDING,
    /** Sudah dikirim ke broker, menunggu ACK alat. */
    SENT,
    /** Alat memastikan perintah dijalankan. */
    EXECUTED,
    /** Pengiriman gagal atau alat melaporkan kegagalan. */
    FAILED,
    /** Dibatalkan sebelum dijalankan. */
    CANCELLED;

    public boolean isTerminal() {
        return this == EXECUTED || this == FAILED || this == CANCELLED;
    }
}
