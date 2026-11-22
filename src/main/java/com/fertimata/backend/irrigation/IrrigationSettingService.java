package com.fertimata.backend.irrigation;

import com.fertimata.backend.ai.AiInputsResponse;
import com.fertimata.backend.ai.AiInputsService;
import com.fertimata.backend.ai.AiServiceClient;
import com.fertimata.backend.ai.AiServiceException;
import com.fertimata.backend.common.exception.BusinessRuleException;
import com.fertimata.backend.fertilization.FertilizationService;
import com.fertimata.backend.irrigation.dto.IrrigationModeResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Mode lama siram: MANUAL (bawaan; durasi isian di jadwal) atau AI (dihitung AI tiap sesi siram, jam tetap dari jadwal).
 * Mode AI hanya boleh dipilih saat AI siap; saat jalan, AI yang gagal tetap aman karena ada durasi cadangan.
 */
@Service
public class IrrigationSettingService {

    private static final Logger log = LoggerFactory.getLogger(IrrigationSettingService.class);

    static final String AI_NOT_CONFIGURED = "AI_NOT_CONFIGURED";
    static final String AI_UNREACHABLE = "AI_UNREACHABLE";
    static final String INPUTS_NOT_READY = "INPUTS_NOT_READY";

    private final IrrigationSettingRepository repository;
    private final AiServiceClient aiClient;
    private final AiInputsService aiInputs;
    private final FertilizationService fertilization;

    public IrrigationSettingService(
            IrrigationSettingRepository repository,
            AiServiceClient aiClient,
            AiInputsService aiInputs,
            FertilizationService fertilization) {
        this.repository = repository;
        this.aiClient = aiClient;
        this.aiInputs = aiInputs;
        this.fertilization = fertilization;
    }

    public IrrigationSetting.Mode mode() {
        return repository.findFirstByOrderByIdAsc().map(IrrigationSetting::getMode).orElse(IrrigationSetting.Mode.MANUAL);
    }

    /** Mode sekarang beserta kesiapan AI (memanggil {@code /health} AI, jadi tidak di dalam transaksi). */
    public IrrigationModeResponse current() {
        return response(repository.findFirstByOrderByIdAsc().orElse(null), notReadyCodes());
    }

    public IrrigationModeResponse update(IrrigationSetting.Mode mode, String username) {
        List<String> codes = notReadyCodes();
        if (mode == IrrigationSetting.Mode.AI && !codes.isEmpty()) {
            throw new BusinessRuleException(
                    "Mode \"Dihitung AI\" belum bisa dipakai: " + explain(codes) + " Lama siram tetap memakai isian jadwal.",
                    Map.of("reason", "AI_NOT_READY", "aiNotReadyCodes", codes));
        }
        IrrigationSetting setting = repository.findFirstByOrderByIdAsc().orElseGet(IrrigationSetting::new);
        setting.setMode(mode);
        setting.setUpdatedBy(username);
        setting = repository.save(setting);
        log.info("Irrigation duration mode set to {} by {}", mode, username);
        return response(setting, codes);
    }

    /** Kode alasan AI belum bisa dipakai; kosong = siap. */
    List<String> notReadyCodes() {
        List<String> codes = new ArrayList<>();
        if (!aiClient.configured()) {
            codes.add(AI_NOT_CONFIGURED);
        } else {
            try {
                aiClient.health();
            } catch (AiServiceException ex) {
                codes.add(AI_UNREACHABLE);
            }
        }
        try {
            AiInputsResponse inputs = aiInputs.inputs();
            if (!inputs.readyForIrrigation()) {
                codes.add(INPUTS_NOT_READY);
            }
        } catch (RuntimeException ex) {
            log.warn("Could not read the AI irrigation inputs: {}", ex.toString());
            codes.add(INPUTS_NOT_READY);
        }
        return codes;
    }

    private IrrigationModeResponse response(IrrigationSetting setting, List<String> codes) {
        return new IrrigationModeResponse(
                setting == null ? IrrigationSetting.Mode.MANUAL : setting.getMode(),
                codes.isEmpty(),
                codes,
                setting == null ? null : setting.getUpdatedAt(),
                setting == null ? null : setting.getUpdatedBy(),
                fertilization.postponedDays());
    }

    private static String explain(List<String> codes) {
        List<String> reasons = new ArrayList<>();
        if (codes.contains(AI_NOT_CONFIGURED)) {
            reasons.add("layanan AI belum diatur.");
        }
        if (codes.contains(AI_UNREACHABLE)) {
            reasons.add("layanan AI tidak bisa dihubungi.");
        }
        if (codes.contains(INPUTS_NOT_READY)) {
            reasons.add("data sensor belum lengkap atau sudah lama tidak diperbarui.");
        }
        return String.join(" ", reasons);
    }
}
