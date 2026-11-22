package com.fertimata.backend.irrigation;

import com.fertimata.backend.ai.AiInputsResponse;
import com.fertimata.backend.ai.AiInputsService;
import com.fertimata.backend.ai.AiServiceClient;
import com.fertimata.backend.ai.AiServiceException;
import com.fertimata.backend.alert.AlertService;
import com.fertimata.backend.alert.AlertSeverity;
import com.fertimata.backend.alert.AlertSource;
import com.fertimata.backend.alert.AlertType;
import com.fertimata.backend.alert.NewAlert;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Menentukan lama siram satu sesi. Mode MANUAL: isian jadwal, tanpa memanggil AI. Mode AI: AI dipanggil SEKALI per
 * sesi (tiap panggilan tercatat di riwayat AI) dan hasilnya dipakai untuk pupuk dan siram:
 *
 * <ul>
 *   <li>detik &gt; 0: dibulatkan (paling sedikit 1 s) dan dipotong {@code maxRunSeconds} pompa;
 *   <li>0 detik: AI menilai tidak perlu siram, bukan kegagalan ({@link Decision#skipsWatering()});
 *   <li>AI gagal, tidak diatur, atau masukan belum siap: isian jadwal sebagai cadangan (FALLBACK) + alert INFO.
 * </ul>
 */
@Component
public class IrrigationDurationResolver {

    private static final Logger log = LoggerFactory.getLogger(IrrigationDurationResolver.class);
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    static final String AI_NO_WATER_NEEDED = "AI_NO_WATER_NEEDED";
    static final String AI_INPUTS_NOT_READY = "AI_INPUTS_NOT_READY";
    static final String AI_UNAVAILABLE = "AI_UNAVAILABLE";

    /**
     * @param seconds detik ke pompa; 0 hanya untuk {@link #skipsWatering()}
     * @param aiSeconds jawaban mentah AI sebelum dipotong; null bila AI tidak menjawab
     * @param reasonCode AI_NO_WATER_NEEDED, AI_INPUTS_NOT_READY atau AI_UNAVAILABLE; null bila tidak relevan
     */
    public record Decision(
            IrrigationRun.DurationSource source, int seconds, Double aiSeconds, String reasonCode, String message) {

        public boolean skipsWatering() {
            return source == IrrigationRun.DurationSource.AI && seconds == 0;
        }
    }

    private final IrrigationSettingService settings;
    private final AiServiceClient aiClient;
    private final AiInputsService aiInputs;
    private final AlertService alertService;

    public IrrigationDurationResolver(
            IrrigationSettingService settings,
            AiServiceClient aiClient,
            AiInputsService aiInputs,
            AlertService alertService) {
        this.settings = settings;
        this.aiClient = aiClient;
        this.aiInputs = aiInputs;
        this.alertService = alertService;
    }

    public static Decision manual(IrrigationScheduleService.Due due) {
        return new Decision(IrrigationRun.DurationSource.MANUAL, due.durationSeconds(), null, null, null);
    }

    /** @param maxRunSeconds batas pompa siram; null = tanpa batas */
    public Decision resolve(IrrigationScheduleService.Due due, Integer maxRunSeconds) {
        if (settings.mode() != IrrigationSetting.Mode.AI) {
            return manual(due);
        }
        if (!aiClient.configured()) {
            return fallback(due, AI_UNAVAILABLE, null, "Layanan AI belum diatur (AI_SERVICE_URL)");
        }
        double seconds;
        try {
            AiInputsResponse inputs = aiInputs.inputs();
            if (!inputs.readyForIrrigation()) {
                return fallback(due, AI_INPUTS_NOT_READY, null, problems(inputs));
            }
            seconds = aiClient.irrigationSeconds(inputs.irrigation());
        } catch (AiServiceException ex) {
            return fallback(due, AI_UNAVAILABLE, null, ex.getMessage());
        } catch (RuntimeException ex) {
            log.error("AI irrigation duration failed unexpectedly", ex);
            return fallback(due, AI_UNAVAILABLE, null, ex.toString());
        }
        if (seconds <= 0) {
            log.info("AI says no watering is needed at {}", HH_MM.format(due.time()));
            return new Decision(IrrigationRun.DurationSource.AI, 0, seconds, AI_NO_WATER_NEEDED,
                    "AI menilai tanah belum perlu disiram; siram dilewati dan pupuk ikut ditunda.");
        }
        int wanted = (int) Math.max(1, Math.round(seconds));
        boolean capped = maxRunSeconds != null && wanted > maxRunSeconds;
        int run = capped ? maxRunSeconds : wanted;
        String message = capped
                ? "AI meminta %d detik, dipotong ke batas pompa %d detik.".formatted(wanted, run)
                : null;
        return new Decision(IrrigationRun.DurationSource.AI, run, seconds, null, message);
    }

    /** AI tidak bisa dipakai: isian jadwal, dan petani diberi tahu lewat alert INFO. */
    private Decision fallback(IrrigationScheduleService.Due due, String reasonCode, Double aiSeconds, String detail) {
        String at = HH_MM.format(due.time());
        log.warn("AI irrigation unusable at {} ({}): {}; using the schedule's {} s", at, reasonCode, detail,
                due.durationSeconds());
        String why = AI_INPUTS_NOT_READY.equals(reasonCode)
                ? "data sensor belum lengkap atau sudah lama tidak diperbarui"
                : "layanan AI tidak bisa dipakai";
        String message = "Siram jam %s memakai lama isian jadwal (%d detik) karena %s.".formatted(
                at, due.durationSeconds(), why);
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("scheduleId", due.id());
        metadata.put("time", at);
        metadata.put("reasonCode", reasonCode);
        metadata.put("detail", detail);
        try {
            alertService.raise(NewAlert.builder(AlertType.IRRIGATION_AI_FALLBACK, AlertSeverity.INFO)
                    .title("Siram memakai lama cadangan")
                    .message(message)
                    .source(AlertSource.SYSTEM)
                    .metadata(metadata)
                    .build());
        } catch (RuntimeException ex) {
            log.error("Could not raise the AI fallback alert", ex);
        }
        return new Decision(IrrigationRun.DurationSource.FALLBACK, due.durationSeconds(), aiSeconds, reasonCode,
                message + " Detail: " + detail);
    }

    /** Hanya masalah form {@code run_irrigation}; field {@code fertilization.*} tidak dipakai siram. */
    private static String problems(AiInputsResponse inputs) {
        List<String> problems = inputs.problems().stream().filter(p -> p.startsWith("irrigation.")).toList();
        return String.join("; ", problems.isEmpty() ? inputs.problems() : problems);
    }
}
