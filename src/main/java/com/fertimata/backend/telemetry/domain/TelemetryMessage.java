package com.fertimata.backend.telemetry.domain;

import com.fertimata.backend.common.domain.BaseEntity;
import com.fertimata.backend.device.Device;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Payload telemetri apa adanya, disimpan untuk pemeriksaan walau ditolak. Metriknya ada di {@link SensorReading}. */
@Entity
@Table(name = "telemetry_message")
@Getter
@Setter
@NoArgsConstructor
public class TelemetryMessage extends BaseEntity {

    /** Null bila device tidak terdaftar. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "device_id")
    private Device device;

    /** Selalu diisi walau device tidak terdaftar, supaya pengirimnya bisa dilacak. */
    @Column(name = "device_code", nullable = false, length = 64)
    private String deviceCode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TelemetrySource source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private TelemetryStatus status;

    /** Alasan ditolak atau diterima sebagian; null bila sukses. */
    @Column(name = "error_message", length = 512)
    private String errorMessage;

    /** Waktu dari alat, atau waktu terima bila alat tidak mengirimnya. */
    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    /** Waktu tiba di server; selalu bisa dipercaya, beda dengan jam alat. */
    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Column(name = "metric_count", nullable = false)
    private int metricCount;

    @Override
    public String toString() {
        return "TelemetryMessage{id=%s, deviceCode=%s, status=%s, metrics=%d}"
                .formatted(getId(), deviceCode, status, metricCount);
    }
}
