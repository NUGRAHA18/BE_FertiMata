package com.fertimata.backend.fertilization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fertimata.backend.actuator.ActuatorCommandService;
import com.fertimata.backend.actuator.domain.ActuatorRepository;
import com.fertimata.backend.ai.AiInputsService;
import com.fertimata.backend.ai.AiServiceClient;
import com.fertimata.backend.ai.AiServiceException;
import com.fertimata.backend.alert.AlertService;
import com.fertimata.backend.alert.AlertSeverity;
import com.fertimata.backend.alert.AlertType;
import com.fertimata.backend.alert.NewAlert;
import com.fertimata.backend.cultivation.CultivationService;
import com.fertimata.backend.support.TestFixtures;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

/** Pupuk ditunda saat AI menilai tidak perlu siram: pencatatan, hitungan hari berturut-turut, dan peringatan. */
@ExtendWith(MockitoExtension.class)
class FertilizationPostponeTest {

    private static final Instant NOW = Instant.parse("2026-11-01T23:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 2);
    private static final String CODE = FertilizationService.POSTPONED_NO_WATER;

    @Mock
    private FertilizationRunRepository repository;

    @Mock
    private FertilizationService service;

    @Mock
    private AiServiceClient aiClient;

    @Mock
    private AlertService alertService;

    private FertilizationCoordinator coordinator;

    @BeforeEach
    void setUp() {
        coordinator = new FertilizationCoordinator(
                repository, service, new FertilizationProperties(null, null, null, null, null, null, null, null, 3),
                aiClient, org.mockito.Mockito.mock(AiInputsService.class), org.mockito.Mockito.mock(ActuatorRepository.class),
                org.mockito.Mockito.mock(ActuatorCommandService.class), alertService,
                org.mockito.Mockito.mock(FertilizationDoseService.class));
        lenient().when(aiClient.configured()).thenReturn(true);
        lenient().when(repository.save(any())).thenAnswer(inv -> {
            FertilizationRun run = inv.getArgument(0);
            TestFixtures.setId(run, 5L);
            return run;
        });
    }

    private void due(boolean due) throws AiServiceException {
        when(aiClient.fertilizationIntervals()).thenReturn(List.of(new AiServiceClient.FertilizationInterval(3, 7)));
        when(service.due(TODAY, 7)).thenReturn(due);
    }

    @Test
    @DisplayName("due: a SKIPPED POSTPONED_NO_WATER run is recorded, no dosing, no alert below the threshold")
    void recordsPostponement() throws Exception {
        due(true);
        when(service.postponedDays()).thenReturn(1);

        coordinator.postponeForNoWater(1L, TODAY, NOW);

        ArgumentCaptor<FertilizationRun> run = ArgumentCaptor.forClass(FertilizationRun.class);
        verify(repository).save(run.capture());
        assertThat(run.getValue().getStatus()).isEqualTo(FertilizationRun.Status.SKIPPED);
        assertThat(run.getValue().getReasonCode()).isEqualTo("POSTPONED_NO_WATER");
        assertThat(run.getValue().getRunDate()).isEqualTo(TODAY);
        assertThat(run.getValue().getIntervalDays()).isEqualTo(7);
        assertThat(run.getValue().getStep()).isNull();
        verify(alertService, never()).raise(any());
    }

    @Test
    @DisplayName("not due: nothing is recorded, there is nothing to postpone")
    void notDueRecordsNothing() throws Exception {
        due(false);

        coordinator.postponeForNoWater(1L, TODAY, NOW);

        verify(repository, never()).save(any());
        verify(alertService, never()).raise(any());
    }

    @Test
    @DisplayName("no AI dosing schedule: nothing to postpone")
    void noSchedule() throws Exception {
        when(aiClient.fertilizationIntervals()).thenReturn(List.of());

        coordinator.postponeForNoWater(1L, TODAY, NOW);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("AI schedule unreadable: nothing recorded and nothing thrown")
    void scheduleUnreadable() throws Exception {
        when(aiClient.fertilizationIntervals()).thenThrow(new AiServiceException("down"));

        coordinator.postponeForNoWater(1L, TODAY, NOW);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("a second no-water session the same day records nothing again (one row and one alert per day)")
    void oncePerDay() throws Exception {
        due(true);
        when(repository.existsByRunDateAndReasonCode(TODAY, CODE)).thenReturn(true);

        coordinator.postponeForNoWater(2L, TODAY, NOW);

        verify(repository, never()).save(any());
        verify(alertService, never()).raise(any());
    }

    @Test
    @DisplayName("3 days in a row: an INFO alert that is not a warning, fertilization is not forced")
    void alertAtThreshold() throws Exception {
        due(true);
        when(service.postponedDays()).thenReturn(3);

        coordinator.postponeForNoWater(1L, TODAY, NOW);

        ArgumentCaptor<NewAlert> alert = ArgumentCaptor.forClass(NewAlert.class);
        verify(alertService).raise(alert.capture());
        assertThat(alert.getValue().type()).isEqualTo(AlertType.FERTILIZATION_POSTPONED);
        assertThat(alert.getValue().severity()).isEqualTo(AlertSeverity.INFO);
        assertThat(alert.getValue().message())
                .isEqualTo("Pupuk tertunda 3 hari karena AI menilai tidak perlu siram. Periksa kondisi tanah.");
    }

    @Test
    @DisplayName("another fertilization still running: left alone")
    void busy() throws Exception {
        when(repository.findFirstByStepIsNotNull()).thenReturn(Optional.of(new FertilizationRun()));

        coordinator.postponeForNoWater(1L, TODAY, NOW);

        verify(repository, never()).save(any());
    }

    /** Hitungan hari berturut-turut ({@link FertilizationService#postponedDays()}). */
    @Nested
    class Streak {

        @Mock
        private FertilizationRunRepository repository;

        @Mock
        private AiServiceClient aiClient;

        @Mock
        private CultivationService cultivationService;

        private FertilizationService service;

        @BeforeEach
        void setUp() {
            lenient().when(cultivationService.zone()).thenReturn(ZoneId.of("Asia/Jakarta"));
            service = new FertilizationService(
                    repository, aiClient, cultivationService,
                    new FertilizationProperties(null, null, null, null, null, null, null, null, 3),
                    Clock.fixed(NOW, ZoneOffset.UTC));
        }

        private void postponed(LocalDate... dates) {
            when(repository.runDatesByReasonCode(org.mockito.ArgumentMatchers.eq(CODE), any(Pageable.class)))
                    .thenReturn(List.of(dates));
        }

        @Test
        @DisplayName("consecutive days up to today are counted")
        void consecutive() {
            postponed(TODAY, TODAY.minusDays(1), TODAY.minusDays(2));

            assertThat(service.postponedDays()).isEqualTo(3);
        }

        @Test
        @DisplayName("yesterday still counts while today has no watering session yet")
        void yesterdayStillCounts() {
            postponed(TODAY.minusDays(1), TODAY.minusDays(2));

            assertThat(service.postponedDays()).isEqualTo(2);
        }

        @Test
        @DisplayName("a gap ends the streak; an old streak is 0")
        void gap() {
            postponed(TODAY, TODAY.minusDays(2));
            assertThat(service.postponedDays()).isEqualTo(1);
        }

        @Test
        @DisplayName("the last postponement more than a day ago means 0")
        void stale() {
            postponed(TODAY.minusDays(3));

            assertThat(service.postponedDays()).isZero();
        }

        @Test
        @DisplayName("days up to the last real fertilization do not count")
        void resetByFertilization() {
            FertilizationRun done = new FertilizationRun();
            done.setRunDate(TODAY.minusDays(1));
            done.setStatus(FertilizationRun.Status.DONE);
            when(repository.findFirstByStatusInOrderByRunDateDescIdDesc(any())).thenReturn(Optional.of(done));
            postponed(TODAY, TODAY.minusDays(1), TODAY.minusDays(2));

            assertThat(service.postponedDays()).isEqualTo(1);
        }

        @Test
        @DisplayName("never postponed: 0")
        void none() {
            postponed();

            assertThat(service.postponedDays()).isZero();
        }
    }
}
