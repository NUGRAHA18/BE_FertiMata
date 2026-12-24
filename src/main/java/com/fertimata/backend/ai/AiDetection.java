package com.fertimata.backend.ai;

import com.fertimata.backend.common.domain.BaseEntity;
import com.fertimata.backend.device.Device;
import com.fertimata.backend.plant.Plant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Hasil model vision dari edge; {@link #label} disimpan apa adanya, backend tidak mengenal kosakata penyakit. */
@Entity
@Table(name = "ai_detection")
@Getter
@Setter
@NoArgsConstructor
public class AiDetection extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "device_id", nullable = false)
    private Device device;

    /** Boleh null: pelacakan per tanaman belum diputuskan. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "plant_id")
    private Plant plant;

    /** Jenis inferensi, mis. {@code DISEASE} atau {@code RIPENESS}. */
    @Column(name = "detection_type", nullable = false, length = 64)
    private String detectionType;

    /** Kelas menurut model; null bila hasil multi-label hanya mengisi {@link #scores}. */
    @Column(length = 128)
    private String label;

    /** Keyakinan model, 0..1. */
    @Column(precision = 5, scale = 4)
    private BigDecimal confidence;

    /** Alamat gambar bukti. TODO(hardware/AI): cara mengirim gambar belum diputuskan. */
    @Column(name = "image_url", length = 512)
    private String imageUrl;

    /** Skor per label, mis. {@code {"Leaf_N_stress": 0.71, "Leaf_K_stress": 0.64}}. Tiap label berdiri sendiri,
     * jadi beberapa bisa tinggi bersamaan. Tanpa ambang batas. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String scores;

    /** Stasiun kamera, ST-01 s.d. ST-10 di Rev A. Teks bebas supaya tata letak baru tidak butuh migrasi. */
    @Column(name = "station_code", length = 32)
    private String stationCode;

    /** Arah kamera: TIMUR atau BARAT di Rev A. Disimpan dalam huruf besar. */
    @Column(name = "pan_direction", length = 16)
    private String panDirection;

    /** Mengelompokkan hasil dari satu pengambilan foto. */
    @Column(name = "capture_id", length = 64)
    private String captureId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String metadata;

    @Column(name = "detected_at", nullable = false)
    private Instant detectedAt;

    @Override
    public String toString() {
        return "AiDetection{id=%s, type=%s, label=%s}".formatted(getId(), detectionType, label);
    }
}
