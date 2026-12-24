package com.fertimata.backend.actuator.domain;

/** Port pengiriman perintah. Service tidak perlu tahu topik, payload, atau broker;
 * mengganti MQTT cukup dengan implementasi baru. */
public interface ActuatorCommandTransport {

    /** Sukses berarti broker menerima, bukan alat sudah bergerak.
     * Melempar {@code MessagePublishException} bila pengiriman gagal. */
    void send(OutboundCommand command);

    /** True bila transport saat ini bisa mengirim. */
    boolean isAvailable();

    /** Nama transport aktif untuk dashboard. */
    String describe();
}
