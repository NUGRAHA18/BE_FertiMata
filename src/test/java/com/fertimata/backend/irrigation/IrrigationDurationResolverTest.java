package com.fertimata.backend.irrigation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fertimata.backend.ai.AiInputsResponse;
import com.fertimata.backend.ai.AiInputsService;
import com.fertimata.backend.ai.AiServiceClient;
import com.fertimata.backend.ai.AiServiceException;
import com.fertimata.backend.alert.AlertService;
import com.fertimata.backend.alert.AlertSeverity;
import com.fertimata.backend.alert.AlertType;
import com.fertimata.backend.alert.NewAlert;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class IrrigationDurationResolverTest {

    private static final IrrigationScheduleService.Due DUE = new IrrigationScheduleService.Due(1L, LocalTime.of(6, 0), 300);
    private static final Map<String, BigDecimal> FORM = Map.of("hst", BigDecimal.TEN);

    @Mock
    private IrrigationSettingService settings;

    @Mock
    private AiServiceClient aiClient;

    @Mock
    private AiInputsService aiInputs;

    @Mock
    private AlertService alertService;

    private IrrigationDurationResolver resolver;

    @BeforeEach
    void setUp() {
        resolver = new IrrigationDurationResolver(settings, aiClient, aiInputs, alertService);
    }

    private void aiMode(boolean ready) {
        when(settings.mode()).thenReturn(IrrigationSetting.Mode.AI);
        when(aiClient.configured()).thenReturn(true);
        when(aiInputs.inputs()).thenReturn(inputs(ready));
    }

    private static AiInputsResponse inputs(boolean ready) {
        return new AiInputsResponse(Instant.EPOCH, 900, 20, null, null, true, ready, Map.of(), FORM, Map.of(),
                ready ? List.of() : List.of("fertilization.ec (tank.ec): no reading", "irrigation.rh (air.humidity): stale, 1820 s old"));
    }

    @Test
    @DisplayName("MANUAL mode: the schedule's seconds, AI never called, no alert")
    void manualUnchanged() {
        when(settings.mode()).thenReturn(IrrigationSetting.Mode.MANUAL);

        IrrigationDurationResolver.Decision d = resolver.resolve(DUE, 150);

        assertThat(d.source()).isEqualTo(IrrigationRun.DurationSource.MANUAL);
        assertThat(d.seconds()).isEqualTo(300);
        assertThat(d.aiSeconds()).isNull();
        assertThat(d.skipsWatering()).isFalse();
        verifyNoInteractions(aiClient, aiInputs, alertService);
    }

    @Test
    @DisplayName("AI seconds > 0 are rounded and used as is when below the pump limit")
    void aiSeconds() throws Exception {
        aiMode(true);
        when(aiClient.irrigationSeconds(FORM)).thenReturn(42.6);

        IrrigationDurationResolver.Decision d = resolver.resolve(DUE, 150);

        assertThat(d.source()).isEqualTo(IrrigationRun.DurationSource.AI);
        assertThat(d.seconds()).isEqualTo(43);
        assertThat(d.aiSeconds()).isEqualTo(42.6);
        assertThat(d.message()).isNull();
        verify(alertService, never()).raise(any());
    }

    @Test
    @DisplayName("AI seconds above the pump's maxRunSeconds are capped, the raw AI answer is kept")
    void aiSecondsCapped() throws Exception {
        aiMode(true);
        when(aiClient.irrigationSeconds(FORM)).thenReturn(200.0);

        IrrigationDurationResolver.Decision d = resolver.resolve(DUE, 150);

        assertThat(d.seconds()).isEqualTo(150);
        assertThat(d.aiSeconds()).isEqualTo(200.0);
        assertThat(d.message()).contains("200").contains("150");
    }

    @Test
    @DisplayName("a tiny positive AI answer still waters for at least 1 s")
    void tinyAnswerIsAtLeastOneSecond() throws Exception {
        aiMode(true);
        when(aiClient.irrigationSeconds(FORM)).thenReturn(0.2);

        assertThat(resolver.resolve(DUE, 150).seconds()).isEqualTo(1);
    }

    @Test
    @DisplayName("AI says 0 s: watering is skipped without an alert and without falling back")
    void aiSaysZero() throws Exception {
        aiMode(true);
        when(aiClient.irrigationSeconds(FORM)).thenReturn(0.0);

        IrrigationDurationResolver.Decision d = resolver.resolve(DUE, 150);

        assertThat(d.skipsWatering()).isTrue();
        assertThat(d.source()).isEqualTo(IrrigationRun.DurationSource.AI);
        assertThat(d.reasonCode()).isEqualTo("AI_NO_WATER_NEEDED");
        verify(alertService, never()).raise(any());
    }

    @Test
    @DisplayName("AI failure: schedule's seconds as FALLBACK, one INFO alert, never treated as 'no water needed'")
    void aiFails() throws Exception {
        aiMode(true);
        when(aiClient.irrigationSeconds(FORM)).thenThrow(new AiServiceException("AI service unreachable"));

        IrrigationDurationResolver.Decision d = resolver.resolve(DUE, 150);

        assertThat(d.source()).isEqualTo(IrrigationRun.DurationSource.FALLBACK);
        assertThat(d.seconds()).isEqualTo(300);
        assertThat(d.reasonCode()).isEqualTo("AI_UNAVAILABLE");
        assertThat(d.skipsWatering()).isFalse();
        ArgumentCaptor<NewAlert> alert = ArgumentCaptor.forClass(NewAlert.class);
        verify(alertService).raise(alert.capture());
        assertThat(alert.getValue().type()).isEqualTo(AlertType.IRRIGATION_AI_FALLBACK);
        assertThat(alert.getValue().severity()).isEqualTo(AlertSeverity.INFO);
        assertThat(alert.getValue().metadata()).containsEntry("reasonCode", "AI_UNAVAILABLE").containsEntry("time", "06:00");
    }

    @Test
    @DisplayName("stale or missing inputs: the AI is not called, FALLBACK with AI_INPUTS_NOT_READY and an INFO alert")
    void inputsNotReady() throws Exception {
        aiMode(false);

        IrrigationDurationResolver.Decision d = resolver.resolve(DUE, 150);

        assertThat(d.source()).isEqualTo(IrrigationRun.DurationSource.FALLBACK);
        assertThat(d.reasonCode()).isEqualTo("AI_INPUTS_NOT_READY");
        assertThat(d.seconds()).isEqualTo(300);
        verify(aiClient, never()).irrigationSeconds(any());
        ArgumentCaptor<NewAlert> alert = ArgumentCaptor.forClass(NewAlert.class);
        verify(alertService).raise(alert.capture());
        assertThat(alert.getValue().type()).isEqualTo(AlertType.IRRIGATION_AI_FALLBACK);
        assertThat(alert.getValue().metadata().get("detail").toString())
                .contains("irrigation.rh")
                .doesNotContain("fertilization.ec");
    }

    @Test
    @DisplayName("AI service not configured: FALLBACK with AI_UNAVAILABLE, AI not called")
    void notConfigured() throws Exception {
        when(settings.mode()).thenReturn(IrrigationSetting.Mode.AI);
        when(aiClient.configured()).thenReturn(false);

        IrrigationDurationResolver.Decision d = resolver.resolve(DUE, 150);

        assertThat(d.source()).isEqualTo(IrrigationRun.DurationSource.FALLBACK);
        assertThat(d.reasonCode()).isEqualTo("AI_UNAVAILABLE");
        verify(aiClient, never()).irrigationSeconds(any());
        verify(alertService).raise(any());
    }

    @Test
    @DisplayName("a failing alert never breaks the fallback")
    void alertErrorIsHarmless() throws Exception {
        aiMode(true);
        when(aiClient.irrigationSeconds(FORM)).thenThrow(new AiServiceException("boom"));
        when(alertService.raise(any())).thenThrow(new IllegalStateException("db down"));

        assertThat(resolver.resolve(DUE, 150).source()).isEqualTo(IrrigationRun.DurationSource.FALLBACK);
    }
}
