package com.fertimata.backend.irrigation;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IrrigationSettingRepository extends JpaRepository<IrrigationSetting, Long> {

    /** Satu-satunya baris (dijaga indeks unik); kosong = mode MANUAL. */
    Optional<IrrigationSetting> findFirstByOrderByIdAsc();
}
