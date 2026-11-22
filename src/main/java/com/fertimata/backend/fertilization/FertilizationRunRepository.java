package com.fertimata.backend.fertilization;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FertilizationRunRepository extends JpaRepository<FertilizationRun, Long> {

    /** Pemupukan yang masih punya langkah (paling banyak satu, dijaga indeks unik). */
    Optional<FertilizationRun> findFirstByStepIsNotNull();

    Optional<FertilizationRun> findFirstByStatusInOrderByRunDateDescIdDesc(Collection<FertilizationRun.Status> statuses);

    boolean existsByRunDateAndReasonCode(LocalDate runDate, String reasonCode);

    Page<FertilizationRun> findAllByOrderByRunDateDescIdDesc(Pageable pageable);

    /** Tanggal berbeda yang punya jalan dengan {@code reasonCode} ini, terbaru dulu. */
    @Query("select distinct r.runDate from FertilizationRun r where r.reasonCode = :reasonCode order by r.runDate desc")
    List<LocalDate> runDatesByReasonCode(@Param("reasonCode") String reasonCode, Pageable pageable);
}
