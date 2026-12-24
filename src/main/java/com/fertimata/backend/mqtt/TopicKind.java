package com.fertimata.backend.mqtt;

/** Jenis kanal broker; backend hanya mengirim di {@link #COMMAND} dan menerima di sisanya. */
public enum TopicKind {
    /** Alat ke backend: bacaan sensor. */
    TELEMETRY(false),
    /** Alat ke backend: heartbeat dan state device/aktuator. */
    STATUS(false),
    /** Backend ke alat: perintah aktuator. */
    COMMAND(true),
    /** Alat ke backend: hasil perintah. */
    COMMAND_ACK(false),
    /** Alat ke backend: hasil model vision. */
    AI(false),
    /** Alat ke backend: gangguan yang dideteksi edge (SSR macet, pompa kering). */
    ALERT(false);

    private final boolean outbound;

    TopicKind(boolean outbound) {
        this.outbound = outbound;
    }

    public boolean isOutbound() {
        return outbound;
    }

    public boolean isInbound() {
        return !outbound;
    }
}
