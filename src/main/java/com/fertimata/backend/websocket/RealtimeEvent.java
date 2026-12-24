package com.fertimata.backend.websocket;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** Bungkus semua pesan realtime. Klien memilah lewat {@code event}, jadi tipe baru tidak merusak klien lama. */
@Schema(name = "RealtimeEvent", description = "Envelope pushed over the WebSocket connection")
public record RealtimeEvent<T>(RealtimeEventType event, Instant timestamp, T data) {

    public static <T> RealtimeEvent<T> of(RealtimeEventType type, T data) {
        return new RealtimeEvent<>(type, Instant.now(), data);
    }
}
