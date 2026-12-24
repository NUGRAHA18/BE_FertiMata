package com.fertimata.backend.actuator.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ActuatorRepository extends JpaRepository<Actuator, Long> {

    Optional<Actuator> findByDeviceIdAndCode(Long deviceId, String code);

    /** Dipakai jadwal siram untuk menemukan pompanya; kode unik di katalog Rev A. */
    Optional<Actuator> findFirstByCode(String code);

    List<Actuator> findByDeviceIdOrderByCodeAsc(Long deviceId);

    @Query("select a from Actuator a join fetch a.device order by a.code asc")
    List<Actuator> findAllWithDevice();

    /** Memuat aktuator beserta device-nya, karena device dibaca setelah transaksi selesai. */
    @Query("select a from Actuator a join fetch a.device where a.id = :id")
    Optional<Actuator> findByIdWithDevice(Long id);
}
