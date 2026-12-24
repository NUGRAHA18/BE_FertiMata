package com.fertimata.backend.websocket;

/** Event ke PWA: satu topik per tipe, semuanya juga dikirim ke {@link #FIREHOSE_DESTINATION}. */
public enum RealtimeEventType {
    SENSOR_READING_UPDATED("/topic/telemetry"),
    DEVICE_STATUS_CHANGED("/topic/devices"),
    ACTUATOR_STATUS_CHANGED("/topic/actuators"),
    ACTUATOR_COMMAND_UPDATED("/topic/actuators/commands"),
    /** Data master aktuator berubah (bukan state alat); payload = {@code GET /api/actuators/{id}}. */
    ACTUATOR_UPDATED("/topic/actuators"),
    /** Data master sensor berubah, termasuk auto-register; payload = {@code GET /api/sensors/{id}}. */
    SENSOR_UPDATED("/topic/sensors"),
    ALERT_CREATED("/topic/alerts"),
    /** Alert yang ada berubah; saat ini hanya karena ditangani operator. */
    ALERT_UPDATED("/topic/alerts"),
    AI_DETECTION_CREATED("/topic/ai");

    public static final String FIREHOSE_DESTINATION = "/topic/events";

    private final String destination;

    RealtimeEventType(String destination) {
        this.destination = destination;
    }

    public String destination() {
        return destination;
    }
}
