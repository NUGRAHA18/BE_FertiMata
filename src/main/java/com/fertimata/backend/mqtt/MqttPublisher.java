package com.fertimata.backend.mqtt;

/** Pengiriman dasar (topik + payload). Service bisnis memakai port domain seperti
 * {@code ActuatorCommandTransport}, tidak membentuk topik sendiri. */
public interface MqttPublisher {

    /** Melempar {@code MessagePublishException} bila pesan tidak bisa diserahkan ke broker. */
    void publish(String topic, String payload);

    /** True bila saat ini bisa mengirim pesan. */
    boolean isConnected();

    /** Nama transport aktif untuk dashboard. */
    String transportName();
}
