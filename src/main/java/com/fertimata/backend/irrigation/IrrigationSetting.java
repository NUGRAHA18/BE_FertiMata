package com.fertimata.backend.irrigation;

import com.fertimata.backend.common.domain.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Mode lama siram (lihat V24): isian petani atau dihitung AI. Satu baris; belum ada = MANUAL. */
@Entity
@Table(name = "irrigation_setting")
@Getter
@Setter
@NoArgsConstructor
public class IrrigationSetting extends AuditedEntity {

    public enum Mode {
        /** Lama siram = durasi di jadwal (isian petani). */
        MANUAL,
        /** Lama siram dihitung fuzzy {@code run_irrigation} AI; jam tetap dari jadwal. */
        AI
    }

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Mode mode = Mode.MANUAL;

    @Column(name = "updated_by", length = 64)
    private String updatedBy;
}
