package com.fertimata.backend.irrigation;

import com.fertimata.backend.common.domain.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Riwayat satu sesi siram terjadwal (V21); berbeda dari kolom last_* di jadwal yang selalu ditimpa. */
@Entity
@Table(name = "irrigation_run")
@Getter
@Setter
@NoArgsConstructor
public class IrrigationRun extends AuditedEntity {

    /** Asal lama siram (V24). */
    public enum DurationSource {
        /** Isian petani di jadwal. */
        MANUAL,
        /** Hasil AI (dipotong batas pompa). */
        AI,
        /** Mode AI, tetapi AI gagal: memakai isian jadwal. */
        FALLBACK
    }

    @Column(name = "run_date", nullable = false)
    private LocalDate runDate;

    @Column(name = "irrigation_schedule_id")
    private Long irrigationScheduleId;

    @Column(name = "scheduled_time", nullable = false)
    private LocalTime scheduledTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private IrrigationSchedule.RunResult result;

    @Column(name = "reason_code", length = 64)
    private String reasonCode;

    @Column(length = 500)
    private String message;

    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    @Enumerated(EnumType.STRING)
    @Column(name = "duration_source", length = 16)
    private DurationSource durationSource;

    /** Jawaban mentah AI (detik), sebelum dibatasi pompa. */
    @Column(name = "ai_duration_seconds", precision = 8, scale = 2)
    private BigDecimal aiDurationSeconds;

    @Column(name = "command_uid", length = 64)
    private String commandUid;

    /** Waktu hasil dicatat; untuk WAITING, waktu hasil akhirnya. */
    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;
}
