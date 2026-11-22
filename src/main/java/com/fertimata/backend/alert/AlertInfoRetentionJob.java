package com.fertimata.backend.alert;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Peringatan INFO adalah kabar rutin ("patroli selesai", "perangkat pulih"), bukan masalah. Agar daftar "Belum ditangani"
 * tidak menumpuk puluhan/ratusan, INFO yang lebih tua dari {@code max-age} ditutup otomatis (tanpa pengguna). Riwayatnya
 * tetap ada (filter "Sudah ditangani"); WARNING dan CRITICAL tidak pernah ditutup otomatis.
 */
@Component
@ConditionalOnProperty(prefix = "app.alerts.info-retention", name = "enabled", havingValue = "true", matchIfMissing = true)
public class AlertInfoRetentionJob {

    private static final Logger log = LoggerFactory.getLogger(AlertInfoRetentionJob.class);

    private final AlertRepository repository;
    private final Clock clock;
    private final Duration maxAge;

    public AlertInfoRetentionJob(AlertRepository repository, Clock clock, @Value("${app.alerts.info-retention.max-age:3d}") Duration maxAge) {
        this.repository = repository;
        this.clock = clock;
        this.maxAge = maxAge;
    }

    @Scheduled(
            fixedDelayString = "${app.alerts.info-retention.interval:1h}",
            initialDelayString = "${app.alerts.info-retention.initial-delay:10m}")
    @Transactional
    public void run() {
        Instant now = Instant.now(clock);
        int closed = repository.acknowledgeOlderThan(AlertSeverity.INFO, now.minus(maxAge), now);
        if (closed > 0) {
            log.info("Auto-acknowledged {} INFO alert(s) older than {}", closed, maxAge);
        }
    }
}
