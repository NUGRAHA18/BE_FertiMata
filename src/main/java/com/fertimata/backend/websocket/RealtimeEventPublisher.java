package com.fertimata.backend.websocket;

/** Mengirim event ke klien; service memakai ini, bukan {@code SimpMessagingTemplate}. */
public interface RealtimeEventPublisher {

    void publish(RealtimeEventType type, Object data);
}
