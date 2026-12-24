package com.fertimata.backend.alert;

import com.fertimata.backend.actuator.domain.Actuator;
import com.fertimata.backend.device.Device;
import com.fertimata.backend.sensor.Sensor;
import java.util.Map;

/** Data untuk memunculkan alert; memakai builder karena umumnya hanya sebagian field diisi. */
public record NewAlert(
        String type,
        AlertSeverity severity,
        String title,
        String message,
        AlertSource source,
        Device relatedDevice,
        Sensor relatedSensor,
        Actuator relatedActuator,
        Map<String, Object> metadata) {

    public static Builder builder(String type, AlertSeverity severity) {
        return new Builder(type, severity);
    }

    public static final class Builder {
        private final String type;
        private final AlertSeverity severity;
        private String title;
        private String message;
        private AlertSource source = AlertSource.SYSTEM;
        private Device relatedDevice;
        private Sensor relatedSensor;
        private Actuator relatedActuator;
        private Map<String, Object> metadata;

        private Builder(String type, AlertSeverity severity) {
            this.type = type;
            this.severity = severity;
        }

        public Builder title(String value) {
            this.title = value;
            return this;
        }

        public Builder message(String value) {
            this.message = value;
            return this;
        }

        public Builder source(AlertSource value) {
            this.source = value;
            return this;
        }

        public Builder device(Device value) {
            this.relatedDevice = value;
            return this;
        }

        public Builder sensor(Sensor value) {
            this.relatedSensor = value;
            return this;
        }

        public Builder actuator(Actuator value) {
            this.relatedActuator = value;
            return this;
        }

        public Builder metadata(Map<String, Object> value) {
            this.metadata = value;
            return this;
        }

        /** Judul dan pesan dipotong sesuai kolom supaya teks panjang tidak menggagalkan penyimpanan. */
        public NewAlert build() {
            return new NewAlert(
                    type,
                    severity,
                    truncate(title, TITLE_LENGTH),
                    truncate(message, MESSAGE_LENGTH),
                    source,
                    relatedDevice,
                    relatedSensor,
                    relatedActuator,
                    metadata);
        }
    }

    /** Ukuran kolom {@code alert.title} dan {@code alert.message}. */
    static final int TITLE_LENGTH = 160;

    static final int MESSAGE_LENGTH = 1000;

    private static String truncate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max - 1) + "…";
    }
}
