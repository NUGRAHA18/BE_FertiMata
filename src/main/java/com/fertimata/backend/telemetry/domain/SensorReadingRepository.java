package com.fertimata.backend.telemetry.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SensorReadingRepository extends JpaRepository<SensorReading, Long> {

    Optional<SensorReading> findFirstBySensorIdOrderByRecordedAtDescIdDesc(Long sensorId);

    Page<SensorReading> findBySensorIdAndRecordedAtBetweenOrderByRecordedAtDesc(
            Long sensorId, Instant from, Instant to, Pageable pageable);

    /** Bacaan terbaru tiap sensor aktif dalam satu query, untuk dashboard. */
    @Query(
            """
            select r from SensorReading r
              join fetch r.sensor s
              join fetch r.device d
            where s.enabled = true
              and r.id in (
                select max(r2.id) from SensorReading r2 group by r2.sensor.id
              )
            order by s.code asc
            """)
    List<SensorReading> findLatestPerSensor();

    long countByReceivedAtAfter(Instant since);

    /** Kovariat kalibrasi: metrik lain dari pesan yang sama (device + recordedAt). */
    List<SensorReading> findByDeviceIdAndMetricKeyInAndRecordedAtIn(
            Long deviceId, Collection<String> metricKeys, Collection<Instant> recordedAt);

    /** Bacaan pertama dalam rentang; bersama yang terakhir dipakai menghitung selisih energi kumulatif. */
    Optional<SensorReading> findFirstByMetricKeyAndRecordedAtBetweenOrderByRecordedAtAsc(
            String metricKey, Instant from, Instant to);

    Optional<SensorReading> findFirstByMetricKeyAndRecordedAtBetweenOrderByRecordedAtDesc(
            String metricKey, Instant from, Instant to);

    /** Semua metrik dari satu pesan; kovariat sampel kalibrasi. */
    List<SensorReading> findByDeviceIdAndRecordedAt(Long deviceId, Instant recordedAt);

    /** Bacaan terakhir pada/sebelum suatu waktu; mengisi nilai sensor di sampel lab. */
    Optional<SensorReading> findFirstBySensorIdAndRecordedAtLessThanEqualOrderByRecordedAtDesc(Long sensorId, Instant at);

    Optional<SensorReading> findFirstByMetricKeyAndRecordedAtLessThanEqualOrderByRecordedAtDesc(String metricKey, Instant at);

    /** Menghapus ≤ {@code batchSize} bacaan sebelum {@code cutoff}; dibatasi LIMIT supaya tidak mengunci tabel. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            value =
                    """
                    DELETE FROM sensor_reading
                    WHERE id IN (
                        SELECT id FROM sensor_reading
                        WHERE recorded_at < :cutoff
                        ORDER BY id
                        LIMIT :batchSize
                    )
                    """,
            nativeQuery = true)
    int deleteBatchRecordedBefore(@Param("cutoff") Instant cutoff, @Param("batchSize") int batchSize);
}
