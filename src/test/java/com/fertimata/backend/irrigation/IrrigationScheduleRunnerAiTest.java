package com.fertimata.backend.irrigation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fertimata.backend.actuator.ActuatorCommandService;
import com.fertimata.backend.actuator.domain.Actuator;
import com.fertimata.backend.actuator.dto.ActuatorCommandRequest;
import com.fertimata.backend.actuator.dto.ActuatorCommandResponse;
import com.fertimata.backend.alert.AlertService;
import com.fertimata.backend.fertilization.FertilizationCoordinator;
import com.fertimata.backend.support.TestFixtures;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Mode siram AI di runner; mode MANUAL ada di {@link IrrigationScheduleRunnerTest}. */
@ExtendWith(MockitoExtension.class)
class IrrigationScheduleRunnerAiTest {

    private static final ZoneId WIB = ZoneId.of("Asia/Jakarta");
    /** 06:02 WIB. */
    private static final Instant NOW = Instant.parse("2026-10-29T23:02:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 30);
    private static final IrrigationScheduleService.Due DUE = new IrrigationScheduleService.Due(1L, LocalTime.of(6, 0), 300);

    @Mock
    private IrrigationScheduleService schedules;

    @Mock
    private ActuatorCommandService commandService;

    @Mock
    private AlertService alertService;

    @Mock
    private ActuatorCommandResponse commandResponse;

    @Mock
    private FertilizationCoordinator fertilization;

    @Mock
    private IrrigationDurationResolver durations;

    private IrrigationScheduleRunner runner;
    private Actuator pump;

    @BeforeEach
    void setUp() {
        runner = new IrrigationScheduleRunner(
                schedules,
                commandService,
                alertService,
                new IrrigationProperties(true, "DIST-PUMP", Duration.ofSeconds(30), Duration.ofMinutes(15)),
                fertilization,
                durations,
                Clock.fixed(NOW, ZoneOffset.UTC));
        pump = TestFixtures.actuator(9L, TestFixtures.device(1L, "PANEL-01"), "DIST-PUMP");
        pump.setMaxRunSeconds(150);
        lenient().when(schedules.zone()).thenReturn(WIB);
        lenient().when(fertilization.beforeIrrigation(any(), any(), any()))
                .thenReturn(FertilizationCoordinator.Decision.PROCEED);
        lenient().when(schedules.due(TODAY, LocalTime.of(6, 2))).thenReturn(List.of(DUE));
        lenient().when(schedules.claim(1L, TODAY, NOW)).thenReturn(true);
    }

    private void pumpAccepts(String uid) {
        when(schedules.pump()).thenReturn(Optional.of(pump));
        when(commandResponse.commandUid()).thenReturn(uid);
        when(commandService.issueSystemCommand(eq(9L), any())).thenReturn(commandResponse);
    }

    @Test
    @DisplayName("AI says 0 s: no pump, fertilization postponed (not decided), history AI_NO_WATER_NEEDED, no alert")
    void aiSaysNoWater() {
        when(schedules.pump()).thenReturn(Optional.of(pump));
        when(durations.resolve(DUE, 150)).thenReturn(new IrrigationDurationResolver.Decision(
                IrrigationRun.DurationSource.AI, 0, 0.0, "AI_NO_WATER_NEEDED", "AI menilai tanah belum perlu disiram"));

        runner.runDue(NOW);

        verify(commandService, never()).issueSystemCommand(any(), any());
        verify(fertilization).postponeForNoWater(1L, TODAY, NOW);
        verify(fertilization, never()).beforeIrrigation(any(), any(), any());
        verify(schedules).record(1L, TODAY, NOW, IrrigationSchedule.RunResult.SKIPPED, "AI_NO_WATER_NEEDED",
                "AI menilai tanah belum perlu disiram", null, null, IrrigationRun.DurationSource.AI, 0.0);
        verify(alertService, never()).raise(any());
    }

    @Test
    @DisplayName("a failing postponement never breaks the skip")
    void postponeErrorIsHarmless() {
        when(schedules.pump()).thenReturn(Optional.of(pump));
        when(durations.resolve(DUE, 150)).thenReturn(new IrrigationDurationResolver.Decision(
                IrrigationRun.DurationSource.AI, 0, 0.0, "AI_NO_WATER_NEEDED", "m"));
        org.mockito.Mockito.doThrow(new IllegalStateException("boom")).when(fertilization)
                .postponeForNoWater(any(), any(), any());

        runner.runDue(NOW);

        verify(schedules).record(1L, TODAY, NOW, IrrigationSchedule.RunResult.SKIPPED, "AI_NO_WATER_NEEDED", "m", null,
                null, IrrigationRun.DurationSource.AI, 0.0);
    }

    @Test
    @DisplayName("AI seconds: the pump runs for the AI's capped seconds, fertilization is decided first, source AI")
    void aiSecondsStartPump() {
        pumpAccepts("cmd-ai");
        when(durations.resolve(DUE, 150)).thenReturn(new IrrigationDurationResolver.Decision(
                IrrigationRun.DurationSource.AI, 150, 212.4, null, "dipotong"));

        runner.runDue(NOW);

        ArgumentCaptor<ActuatorCommandRequest> request = ArgumentCaptor.forClass(ActuatorCommandRequest.class);
        verify(commandService).issueSystemCommand(eq(9L), request.capture());
        assertThat(request.getValue().parameters()).isEqualTo(Map.of("durationSeconds", 150));
        verify(fertilization).beforeIrrigation(1L, TODAY, NOW);
        verify(schedules).record(1L, TODAY, NOW, IrrigationSchedule.RunResult.STARTED, null, "dipotong", "cmd-ai", 150,
                IrrigationRun.DurationSource.AI, 212.4);
    }

    @Test
    @DisplayName("fallback: schedule's seconds, fertilization still decides and is not postponed, source FALLBACK")
    void fallbackStillFertilizesAndWaters() {
        pumpAccepts("cmd-fb");
        when(durations.resolve(DUE, 150)).thenReturn(new IrrigationDurationResolver.Decision(
                IrrigationRun.DurationSource.FALLBACK, 300, null, "AI_UNAVAILABLE", "cadangan"));

        runner.runDue(NOW);

        verify(fertilization).beforeIrrigation(1L, TODAY, NOW);
        verify(fertilization, never()).postponeForNoWater(any(), any(), any());
        verify(schedules).record(1L, TODAY, NOW, IrrigationSchedule.RunResult.STARTED, null, "cadangan", "cmd-fb", 300,
                IrrigationRun.DurationSource.FALLBACK, null);
    }

    @Test
    @DisplayName("fertilization first: the AI seconds wait in the WAITING row and are used after mixing")
    void waitingKeepsAiDuration() {
        when(schedules.pump()).thenReturn(Optional.of(pump));
        when(durations.resolve(DUE, 150)).thenReturn(new IrrigationDurationResolver.Decision(
                IrrigationRun.DurationSource.AI, 90, 90.2, null, null));
        when(fertilization.beforeIrrigation(1L, TODAY, NOW)).thenReturn(FertilizationCoordinator.Decision.DEFERRED);

        runner.runDue(NOW);

        verify(commandService, never()).issueSystemCommand(any(), any());
        verify(schedules).record(1L, TODAY, NOW, IrrigationSchedule.RunResult.WAITING, "FERTILIZING",
                "Fertilizing first; watering starts after mixing.", null, 90, IrrigationRun.DurationSource.AI, 90.2);
    }

    @Test
    @DisplayName("after mixing the planned AI seconds are used and the AI is not asked again")
    void startsAfterFertilizationWithPlannedSeconds() {
        when(schedules.find(1L)).thenReturn(Optional.of(DUE));
        when(schedules.planned(1L, TODAY)).thenReturn(Optional.of(
                new IrrigationScheduleService.Planned(IrrigationRun.DurationSource.AI, 90, 90.2)));
        pumpAccepts("cmd-w");

        runner.startAfterFertilization(1L, TODAY, NOW);

        verify(durations, never()).resolve(any(), any());
        verify(schedules).record(1L, TODAY, NOW, IrrigationSchedule.RunResult.STARTED, null, null, "cmd-w", 90,
                IrrigationRun.DurationSource.AI, 90.2);
    }

    @Test
    @DisplayName("a failure while deciding the duration never stops the watering: schedule's seconds, as MANUAL")
    void decisionErrorFallsBackToSchedule() {
        pumpAccepts("cmd-e");
        when(durations.resolve(DUE, 150)).thenThrow(new IllegalStateException("boom"));

        runner.runDue(NOW);

        verify(schedules).record(1L, TODAY, NOW, IrrigationSchedule.RunResult.STARTED, null, null, "cmd-e", 300);
    }
}
