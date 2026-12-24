package com.fertimata.backend.device;

import com.fertimata.backend.common.domain.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Device edge di broker, dikenali lewat {@code deviceCode} (juga dipakai di topik MQTT). */
@Entity
@Table(name = "device")
@Getter
@Setter
@NoArgsConstructor
public class Device extends AuditedEntity {

    /** Pengenal tetap, juga dipakai membentuk topik MQTT. */
    @Column(name = "device_code", nullable = false, unique = true, length = 64)
    private String deviceCode;

    @Column(nullable = false, length = 128)
    private String name;

    /** Jenis bebas, mis. {@code EDGE_GATEWAY}. TODO(hardware): jadikan enum setelah daftar jenis device final. */
    @Column(length = 64)
    private String type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DeviceStatus status = DeviceStatus.UNKNOWN;

    /** Terakhir ada kabar dari device (heartbeat, telemetri, atau status). */
    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    @Column(length = 255)
    private String description;

    /** Atribut dari alat (firmware, versi agent); JSON supaya atribut baru tidak butuh migrasi. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String metadata;

    /** Sumber daya terakhir ({@code MAINS}/{@code BATTERY}) menurut alat; null bila tidak dilaporkan. */
    @Column(name = "power_source", length = 16)
    private String powerSource;

    @Column(name = "power_source_updated_at")
    private Instant powerSourceUpdatedAt;

    public Device(String deviceCode, String name, String type) {
        this.deviceCode = deviceCode;
        this.name = name;
        this.type = type;
        this.status = DeviceStatus.UNKNOWN;
    }

    /** Mencatat kabar dari device dan menandainya online. */
    public void markSeen(Instant seenAt) {
        this.lastSeenAt = seenAt;
        this.status = DeviceStatus.ONLINE;
    }

    public void reportPowerSource(String source, Instant reportedAt) {
        this.powerSource = source;
        this.powerSourceUpdatedAt = reportedAt;
    }

    @Override
    public String toString() {
        return "Device{id=%s, deviceCode=%s, status=%s}".formatted(getId(), deviceCode, status);
    }
}
