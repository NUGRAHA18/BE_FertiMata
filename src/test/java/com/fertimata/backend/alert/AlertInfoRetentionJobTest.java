package com.fertimata.backend.alert;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class AlertInfoRetentionJobTest {

    private final Instant now = Instant.parse("2026-11-22T10:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);

    @Test
    void closesOnlyInfoAlertsOlderThanMaxAge() {
        AlertRepository repository = mock(AlertRepository.class);
        when(repository.acknowledgeOlderThan(eq(AlertSeverity.INFO), any(), any())).thenReturn(5);

        new AlertInfoRetentionJob(repository, clock, Duration.ofDays(3)).run();

        verify(repository).acknowledgeOlderThan(AlertSeverity.INFO, now.minus(Duration.ofDays(3)), now);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void neverTouchesWarningOrCritical() {
        AlertRepository repository = mock(AlertRepository.class);

        new AlertInfoRetentionJob(repository, clock, Duration.ofDays(1)).run();

        verify(repository).acknowledgeOlderThan(eq(AlertSeverity.INFO), any(), any());
        verifyNoMoreInteractions(repository);
    }
}
