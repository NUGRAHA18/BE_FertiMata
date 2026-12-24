package com.fertimata.backend.mqtt;

/** Mengubah payload satu jenis pesan menjadi panggilan service; tanpa logika bisnis. */
public interface MqttMessageHandler {

    TopicKind handles();

    /** {@code deviceCode} dari topik, bukan payload. */
    void handle(String deviceCode, String payload);
}
