package com.fertimata.backend.sensor;

import com.fertimata.backend.common.domain.AuditedEntity;
import com.fertimata.backend.device.Device;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Satu kanal ukur pada device. Jenisnya berupa data ({@link #type}, {@link #metricKey}),
 * jadi sensor baru tidak butuh migrasi. */
@Entity
@Table(
        name = "sensor",
        uniqueConstraints = {
            @UniqueConstraint(name = "uk_sensor_device_code", columnNames = {"device_id", "code"}),
            @UniqueConstraint(name = "uk_sensor_device_metric", columnNames = {"device_id", "metric_key"})
        })
@Getter
@Setter
@NoArgsConstructor
public class Sensor extends AuditedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "device_id", nullable = false)
    private Device device;

    /** Kode untuk operator, unik dalam satu device. */
    @Column(nullable = false, length = 64)
    private String code;

    /** Kunci di payload telemetri (mis. {@code temperature}); terpisah dari {@link #code}. */
    @Column(name = "metric_key", nullable = false, length = 64)
    private String metricKey;

    @Column(nullable = false, length = 128)
    private String name;

    /** Jenis sensor, mis. {@code TEMPERATURE}. TODO(hardware): teks bebas sampai katalog sensor final. */
    @Column(length = 64)
    private String type;

    /** Satuan nilai, mis. {@code C} atau {@code mS/cm}. */
    @Column(length = 32)
    private String unit;

    @Column(nullable = false)
    private boolean enabled = true;

    /** Dibuat otomatis dari metrik tak dikenal; nonaktif sampai ditinjau operator, datanya tetap disimpan. */
    @Column(name = "auto_registered", nullable = false)
    private boolean autoRegistered = false;

    @Column(length = 255)
    private String description;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String metadata;

    public Sensor(Device device, String code, String metricKey, String name, String type, String unit) {
        this.device = device;
        this.code = code;
        this.metricKey = metricKey;
        this.name = name;
        this.type = type;
        this.unit = unit;
        this.enabled = true;
    }

    @Override
    public String toString() {
        return "Sensor{id=%s, code=%s, metricKey=%s}".formatted(getId(), code, metricKey);
    }
}
