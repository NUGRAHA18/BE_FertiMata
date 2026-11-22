package com.fertimata.backend.alert;

import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AlertRepository extends JpaRepository<Alert, Long>, JpaSpecificationExecutor<Alert> {

    long countByAcknowledgedFalse();

    long countByAcknowledgedFalseAndSeverity(AlertSeverity severity);

    /** Used to avoid raising the same infrastructure alert again while it is still unacknowledged. */
    boolean existsByTypeAndRelatedDeviceIdAndAcknowledgedFalse(String type, Long deviceId);

    boolean existsByTypeAndRelatedSensorIdAndAcknowledgedFalse(String type, Long sensorId);

    boolean existsByTypeAndRelatedActuatorIdAndAcknowledgedFalse(String type, Long actuatorId);

    boolean existsByTypeAndRelatedActuatorIdAndAcknowledgedAtAfter(String type, Long actuatorId, Instant since);

    /** Menutup (tanpa pengguna) alert dengan tingkat ini yang dibuat sebelum {@code cutoff}; mengembalikan jumlah baris. */
    @Modifying(clearAutomatically = true)
    @Query("""
            update Alert a set a.acknowledged = true, a.acknowledgedAt = :now
            where a.acknowledged = false and a.severity = :severity and a.createdAt < :cutoff
            """)
    int acknowledgeOlderThan(@Param("severity") AlertSeverity severity, @Param("cutoff") Instant cutoff, @Param("now") Instant now);

    @Query("select a from Alert a where a.acknowledged = false order by a.severity desc, a.createdAt desc")
    List<Alert> findActive(Pageable pageable);
}
