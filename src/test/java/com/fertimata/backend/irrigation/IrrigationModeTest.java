package com.fertimata.backend.irrigation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fertimata.backend.ai.AiInputsResponse;
import com.fertimata.backend.ai.AiInputsService;
import com.fertimata.backend.ai.AiServiceClient;
import com.fertimata.backend.ai.AiServiceException;
import com.fertimata.backend.common.exception.BusinessRuleException;
import com.fertimata.backend.fertilization.FertilizationService;
import com.fertimata.backend.irrigation.dto.IrrigationModeRequest;
import com.fertimata.backend.irrigation.dto.IrrigationModeResponse;
import com.fertimata.backend.security.auth.CurrentUserProvider;
import java.math.BigDecimal;
import java.time.Instant;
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
import org.springframework.security.access.prepost.PreAuthorize;

/** Pengaturan mode siram dan endpoint {@code /api/irrigation/mode}. */
@ExtendWith(MockitoExtension.class)
class IrrigationModeTest {

    @Mock
    private IrrigationSettingRepository repository;

    @Mock
    private AiServiceClient aiClient;

    @Mock
    private AiInputsService aiInputs;

    @Mock
    private FertilizationService fertilization;

    @Mock
    private CurrentUserProvider currentUser;

    private IrrigationSettingService service;
    private IrrigationModeController controller;

    @BeforeEach
    void setUp() {
        service = new IrrigationSettingService(repository, aiClient, aiInputs, fertilization);
        controller = new IrrigationModeController(service, currentUser);
    }

    private static AiInputsResponse inputs(boolean irrigationReady) {
        return new AiInputsResponse(Instant.EPOCH, 900, 20, null, null, false, irrigationReady, Map.of(),
                Map.<String, BigDecimal>of(), Map.of(), List.of());
    }

    private void aiReady() throws Exception {
        when(aiClient.configured()).thenReturn(true);
        when(aiClient.health()).thenReturn("ok");
        when(aiInputs.inputs()).thenReturn(inputs(true));
    }

    @Test
    @DisplayName("no row yet: MANUAL, never changed, with the AI readiness and postponed days")
    void defaultsToManual() throws Exception {
        aiReady();
        when(repository.findFirstByOrderByIdAsc()).thenReturn(Optional.empty());
        when(fertilization.postponedDays()).thenReturn(2);

        IrrigationModeResponse response = controller.mode();

        assertThat(response.mode()).isEqualTo(IrrigationSetting.Mode.MANUAL);
        assertThat(response.aiReady()).isTrue();
        assertThat(response.aiNotReadyCodes()).isEmpty();
        assertThat(response.updatedAt()).isNull();
        assertThat(response.updatedBy()).isNull();
        assertThat(response.fertilizationPostponedDays()).isEqualTo(2);
        assertThat(service.mode()).isEqualTo(IrrigationSetting.Mode.MANUAL);
    }

    @Test
    @DisplayName("not ready: every reason is listed")
    void notReadyCodes() throws Exception {
        when(aiClient.configured()).thenReturn(true);
        when(aiClient.health()).thenThrow(new AiServiceException("down"));
        when(aiInputs.inputs()).thenReturn(inputs(false));
        when(repository.findFirstByOrderByIdAsc()).thenReturn(Optional.empty());

        IrrigationModeResponse response = controller.mode();

        assertThat(response.aiReady()).isFalse();
        assertThat(response.aiNotReadyCodes()).containsExactly("AI_UNREACHABLE", "INPUTS_NOT_READY");
    }

    @Test
    @DisplayName("AI service not configured is reported without calling /health")
    void notConfigured() throws Exception {
        when(aiClient.configured()).thenReturn(false);
        when(aiInputs.inputs()).thenReturn(inputs(true));
        when(repository.findFirstByOrderByIdAsc()).thenReturn(Optional.empty());

        assertThat(controller.mode().aiNotReadyCodes()).containsExactly("AI_NOT_CONFIGURED");
        verify(aiClient, never()).health();
    }

    @Test
    @DisplayName("PUT AI when ready: saved with who changed it")
    void chooseAi() throws Exception {
        aiReady();
        when(repository.findFirstByOrderByIdAsc()).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(currentUser.username()).thenReturn(Optional.of("petani"));

        IrrigationModeResponse response = controller.setMode(new IrrigationModeRequest(IrrigationSetting.Mode.AI));

        ArgumentCaptor<IrrigationSetting> saved = ArgumentCaptor.forClass(IrrigationSetting.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getMode()).isEqualTo(IrrigationSetting.Mode.AI);
        assertThat(saved.getValue().getUpdatedBy()).isEqualTo("petani");
        assertThat(response.mode()).isEqualTo(IrrigationSetting.Mode.AI);
        assertThat(response.updatedBy()).isEqualTo("petani");
    }

    @Test
    @DisplayName("PUT AI when not ready: 409 AI_NOT_READY with the codes, nothing saved")
    void chooseAiNotReady() throws Exception {
        when(aiClient.configured()).thenReturn(true);
        when(aiClient.health()).thenReturn("ok");
        when(aiInputs.inputs()).thenReturn(inputs(false));

        assertThatThrownBy(() -> controller.setMode(new IrrigationModeRequest(IrrigationSetting.Mode.AI)))
                .isInstanceOfSatisfying(BusinessRuleException.class, ex -> {
                    assertThat(ex.details()).containsEntry("reason", "AI_NOT_READY");
                    assertThat(ex.details().get("aiNotReadyCodes")).isEqualTo(List.of("INPUTS_NOT_READY"));
                    assertThat(ex.getMessage()).contains("data sensor");
                });
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("PUT MANUAL is always allowed, even when the AI is down")
    void chooseManualAlwaysAllowed() throws Exception {
        when(aiClient.configured()).thenReturn(false);
        when(aiInputs.inputs()).thenReturn(inputs(false));
        IrrigationSetting existing = new IrrigationSetting();
        existing.setMode(IrrigationSetting.Mode.AI);
        when(repository.findFirstByOrderByIdAsc()).thenReturn(Optional.of(existing));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(currentUser.username()).thenReturn(Optional.of("petani"));

        IrrigationModeResponse response = controller.setMode(new IrrigationModeRequest(IrrigationSetting.Mode.MANUAL));

        assertThat(response.mode()).isEqualTo(IrrigationSetting.Mode.MANUAL);
        assertThat(response.aiReady()).isFalse();
    }

    @Test
    @DisplayName("only OPERATOR may change the mode; any logged-in role may read it")
    void roles() throws Exception {
        PreAuthorize put = IrrigationModeController.class
                .getMethod("setMode", IrrigationModeRequest.class)
                .getAnnotation(PreAuthorize.class);
        assertThat(put).isNotNull();
        assertThat(put.value()).isEqualTo("hasRole('OPERATOR')");
        assertThat(IrrigationModeController.class.getMethod("mode").getAnnotation(PreAuthorize.class)).isNull();
    }
}
