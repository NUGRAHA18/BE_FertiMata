package com.fertimata.backend.dev;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** KHUSUS DEVELOPMENT: pengaturan simulator. Rentang metrik hanya contoh, bukan angka agronomi. */
@ConfigurationProperties(prefix = "app.dev")
public record DevProperties(Simulator simulator) {

    /** {@code interval}: jeda antar pengiriman telemetri dan heartbeat. */
    public record Simulator(boolean enabled, Duration interval, List<SimulatedDevice> devices) {

        public Simulator {
            devices = devices == null ? List.of() : devices;
        }
    }

    /** Kode harus ada di katalog; kosongkan powerSource bila tidak dilaporkan; tanpa metrik = heartbeat saja. */
    public record SimulatedDevice(String code, String powerSource, List<Metric> metrics) {

        public SimulatedDevice {
            metrics = metrics == null ? List.of() : metrics;
        }
    }

    public record Metric(String key, BigDecimal min, BigDecimal max, Integer scale) {}
}
