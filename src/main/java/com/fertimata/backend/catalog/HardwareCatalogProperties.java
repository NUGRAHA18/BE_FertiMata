package com.fertimata.backend.catalog;

import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Inventaris hardware dari konfigurasi (bawaan {@code classpath:hardware/fertimata-rev-a.yml}, env
 * {@code HARDWARE_CATALOG_LOCATION}). Pengkabelan di {@code metadata} hanya info; acuannya ada di edge agent. */
@ConfigurationProperties(prefix = "app.catalog")
public record HardwareCatalogProperties(boolean enabled, String name, List<DeviceEntry> devices) {

    public HardwareCatalogProperties {
        devices = devices == null ? List.of() : devices;
    }

    public record DeviceEntry(
            String code,
            String name,
            String type,
            String description,
            Map<String, String> metadata,
            List<SensorEntry> sensors,
            List<ActuatorEntry> actuators) {

        public DeviceEntry {
            sensors = sensors == null ? List.of() : sensors;
            actuators = actuators == null ? List.of() : actuators;
        }
    }

    /** {@code enabled} bawaan true; false untuk kanal yang terpasang tetapi belum dipercaya. */
    public record SensorEntry(
            String code,
            String metricKey,
            String name,
            String type,
            String unit,
            String description,
            Boolean enabled,
            Map<String, String> metadata) {}

    public record ActuatorEntry(
            String code,
            String name,
            String type,
            String description,
            Integer maxRunSeconds,
            Boolean enabled,
            Map<String, String> metadata) {}
}
