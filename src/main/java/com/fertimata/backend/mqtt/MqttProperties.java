package com.fertimata.backend.mqtt;

import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Pengaturan broker dan topik. Nama topik belum final, jadi semuanya template di sini, bukan di kode Java.
 * {@code enabled=false} memakai loopback tanpa broker. */
@ConfigurationProperties(prefix = "app.mqtt")
public record MqttProperties(
        boolean enabled,
        String brokerUrl,
        String clientId,
        String username,
        String password,
        int qos,
        Duration keepAlive,
        Duration connectionTimeout,
        Duration completionTimeout,
        boolean cleanStart,
        boolean automaticReconnect,
        Map<TopicKind, String> topics) {

    /** Diganti kode device saat topik dibentuk. */
    public static final String DEVICE_PLACEHOLDER = "{deviceId}";

    /** Kredensial tidak boleh ikut tercetak. */
    @Override
    public String toString() {
        return "MqttProperties{enabled=%s, brokerUrl=%s, clientId=%s, qos=%d}"
                .formatted(enabled, brokerUrl, clientId, qos);
    }
}
