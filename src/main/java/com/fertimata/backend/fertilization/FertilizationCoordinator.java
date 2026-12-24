package com.fertimata.backend.fertilization;

import com.fertimata.backend.actuator.ActuatorCommandService;
import com.fertimata.backend.actuator.domain.Actuator;
import com.fertimata.backend.actuator.domain.ActuatorRepository;
import com.fertimata.backend.actuator.dto.ActuatorCommandRequest;
import com.fertimata.backend.actuator.dto.ActuatorCommandResponse;
import com.fertimata.backend.ai.AiInputsResponse;
import com.fertimata.backend.ai.AiInputsService;
import com.fertimata.backend.ai.AiServiceClient;
import com.fertimata.backend.ai.AiServiceException;
import com.fertimata.backend.ai.NoPhotoException;
import com.fertimata.backend.alert.AlertService;
import com.fertimata.backend.alert.AlertSeverity;
import com.fertimata.backend.alert.AlertSource;
import com.fertimata.backend.alert.AlertType;
import com.fertimata.backend.alert.NewAlert;
import com.fertimata.backend.common.exception.ApiException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Pemupukan otomatis mengikuti aturan layanan AI (keputusan 2 Nov 2026):
 * <ul>
 *   <li>jarak hari dari jadwal dosing AI; dosing pada sesi siram pertama yang jatuh tempo;
 *   <li>takaran N/P/K dari AI atau ml isian petani ({@link FertilizationDoseService}); tidak dosing bila EC/pH hilang
 *       atau basi (S9);
 *   <li>aduk menyala dulu, pompa N, P, K bergantian, aduk {@code mix-seconds}, lalu siram.
 * </ul>
 * Semua perintah lewat jalur biasa, jadi aturan keselamatan tetap berlaku. Langkah disimpan di {@code fertilization_run}
 * supaya restart backend tidak mengulang dosing. */
@Component
public class FertilizationCoordinator {

    private static final Logger log = LoggerFactory.getLogger(FertilizationCoordinator.class);

    static final String AI_UNAVAILABLE = "AI_UNAVAILABLE";
    static final String AI_INPUTS_NOT_READY = "AI_INPUTS_NOT_READY";
    /** Tidak ada foto patroli segar, jadi AI tidak dipanggil. */
    static final String AI_NO_PHOTO = "AI_NO_PHOTO";
    static final String PUMP_UNAVAILABLE = "PUMP_UNAVAILABLE";
    static final String AI_NO_DOSE_NEEDED = "AI_NO_DOSE_NEEDED";
    static final String AI_CAPPED = "AI_CAPPED";
    static final String BACKEND_DOWN = "BACKEND_DOWN";
    /** Takaran manual: EC/pH drum hilang atau basi (S9). */
    static final String TANK_DATA_NOT_READY = "TANK_DATA_NOT_READY";
    /** Takaran manual melebihi batas pompa (mis. kalibrasi berubah setelah disimpan). */
    static final String DOSE_CAPPED = "DOSE_CAPPED";
    /** Field yang wajib segar di mode manual (S9). */
    private static final List<String> TANK_FIELDS = List.of("ec", "ph");

    /** Jawaban untuk sesi siram yang jatuh tempo. */
    public enum Decision {
        /** Tidak ada pemupukan; siram seperti biasa. */
        PROCEED,
        /** Pemupukan dimulai; siram dijalankan {@link FertilizationRunner} setelah aduk selesai. */
        DEFERRED,
        /** Pemupukan lain sedang berjalan; sesi ini dilewati karena pompa siram pasti ditolak. */
        BUSY
    }

    /** Sesi siram yang menunggu pemupukan; {@code missed} = backend mati terlalu lama, tidak dikejar. */
    public record Irrigate(Long scheduleId, LocalDate date, boolean missed) {}

    private record Pumps(Actuator nitrogen, Actuator phosphorus, Actuator potassium, Actuator stirrer) {}

    private final FertilizationRunRepository repository;
    private final FertilizationService service;
    private final FertilizationProperties properties;
    private final AiServiceClient aiClient;
    private final AiInputsService aiInputs;
    private final ActuatorRepository actuatorRepository;
    private final ActuatorCommandService commandService;
    private final AlertService alertService;
    private final FertilizationDoseService doses;

    public FertilizationCoordinator(
            FertilizationRunRepository repository,
            FertilizationService service,
            FertilizationProperties properties,
            AiServiceClient aiClient,
            AiInputsService aiInputs,
            ActuatorRepository actuatorRepository,
            ActuatorCommandService commandService,
            AlertService alertService,
            FertilizationDoseService doses) {
        this.repository = repository;
        this.service = service;
        this.properties = properties;
        this.aiClient = aiClient;
        this.aiInputs = aiInputs;
        this.actuatorRepository = actuatorRepository;
        this.commandService = commandService;
        this.alertService = alertService;
        this.doses = doses;
    }

    /** Dipanggil runner siram tepat sebelum menyalakan pompa siram. */
    public Decision beforeIrrigation(Long scheduleId, LocalDate today, Instant now) {
        if (!properties.enabled() || !aiClient.configured()) {
            return Decision.PROCEED;
        }
        if (repository.findFirstByStepIsNotNull().isPresent()) {
            return Decision.BUSY;
        }
        Optional<AiServiceClient.FertilizationInterval> row;
        try {
            row = FertilizationService.pick(aiClient.fertilizationIntervals());
        } catch (AiServiceException ex) {
            // Tanpa jadwal AI, jatuh tempo tidak bisa diketahui; dicatat sekali sehari.
            notPoured(scheduleId, today, now, FertilizationRun.Status.FAILED, AI_UNAVAILABLE,
                    "Could not read the AI fertilization schedule: " + ex.getMessage(), null);
            return Decision.PROCEED;
        }
        if (row.isEmpty()) {
            return Decision.PROCEED;
        }
        int interval = row.get().intervalDays();
        if (!service.due(today, interval)) {
            return Decision.PROCEED;
        }
        boolean manual = doses.mode() == FertilizationDoseSetting.Mode.MANUAL;
        AiInputsResponse inputs = aiInputs.inputs();
        if (manual) {
            List<String> missing = TANK_FIELDS.stream().filter(f -> inputs.fertilization().get(f) == null).toList();
            if (!missing.isEmpty()) {
                notPoured(scheduleId, today, now, FertilizationRun.Status.SKIPPED, TANK_DATA_NOT_READY,
                        tankProblems(inputs, missing), interval);
                return Decision.PROCEED;
            }
        } else if (!inputs.readyForFertilization()) {
            notPoured(scheduleId, today, now, FertilizationRun.Status.SKIPPED, AI_INPUTS_NOT_READY,
                    fertilizationProblems(inputs), interval);
            return Decision.PROCEED;
        }
        Optional<Pumps> pumps = pumps();
        if (pumps.isEmpty()) {
            notPoured(scheduleId, today, now, FertilizationRun.Status.SKIPPED, PUMP_UNAVAILABLE,
                    "Dosing pumps %s/%s/%s or stirrer %s not found or disabled".formatted(
                            properties.actuators().nitrogen(), properties.actuators().phosphorus(),
                            properties.actuators().potassium(), properties.actuators().stirrer()), interval);
            return Decision.PROCEED;
        }
        if (manual) {
            FertilizationDoseService.ManualDose dose;
            try {
                dose = doses.manualDose(pumps.get().nitrogen(), pumps.get().phosphorus(), pumps.get().potassium());
            } catch (FertilizationDoseService.DoseUnavailableException ex) {
                notPoured(scheduleId, today, now, FertilizationRun.Status.SKIPPED, ex.reasonCode(), ex.getMessage(),
                        interval);
                return Decision.PROCEED;
            }
            return start(scheduleId, today, now, interval, null, dose, pumps.get());
        }
        AiServiceClient.Dose dose;
        try {
            dose = aiClient.fertilizationDose(inputs.fertilization());
        } catch (NoPhotoException ex) {
            notPoured(scheduleId, today, now, FertilizationRun.Status.SKIPPED, AI_NO_PHOTO, ex.getMessage(), interval);
            return Decision.PROCEED;
        } catch (AiServiceException ex) {
            notPoured(scheduleId, today, now, FertilizationRun.Status.FAILED, AI_UNAVAILABLE, ex.getMessage(), interval);
            return Decision.PROCEED;
        }
        return start(scheduleId, today, now, interval, dose, null, pumps.get());
    }

    /** AI menilai tidak perlu siram, jadi pupuk yang jatuh tempo ikut ditunda dan dicoba lagi di sesi berikutnya.
     * AI pupuk tidak dipanggil; dicatat SKIPPED {@code POSTPONED_NO_WATER} sekali per hari. Setelah
     * {@code postpone-alert-days} hari berturut-turut muncul alert INFO. */
    public void postponeForNoWater(Long scheduleId, LocalDate today, Instant now) {
        if (!properties.enabled() || !aiClient.configured() || repository.findFirstByStepIsNotNull().isPresent()) {
            return;
        }
        Optional<AiServiceClient.FertilizationInterval> row;
        try {
            row = FertilizationService.pick(aiClient.fertilizationIntervals());
        } catch (AiServiceException ex) {
            log.warn("Could not read the AI fertilization schedule to postpone fertilization: {}", ex.getMessage());
            return;
        }
        if (row.isEmpty() || !service.due(today, row.get().intervalDays())) {
            return;
        }
        log.info("Fertilization due but postponed: the AI says no watering is needed today");
        if (repository.existsByRunDateAndReasonCode(today, FertilizationService.POSTPONED_NO_WATER)) {
            return;
        }
        FertilizationRun run = new FertilizationRun();
        run.setRunDate(today);
        run.setIrrigationScheduleId(scheduleId);
        run.setIntervalDays(row.get().intervalDays());
        run.setStatus(FertilizationRun.Status.SKIPPED);
        run.setReasonCode(FertilizationService.POSTPONED_NO_WATER);
        run.setMessage("Fertilization is due but the AI says no watering is needed; it follows the next watering.");
        run.setStartedAt(now);
        run.setFinishedAt(now);
        run = repository.save(run);
        int days = service.postponedDays();
        if (days >= properties.postponeAlertDays()) {
            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("fertilizationRunId", run.getId());
            metadata.put("days", days);
            alertService.raise(NewAlert.builder(AlertType.FERTILIZATION_POSTPONED, AlertSeverity.INFO)
                    .title("Pupuk tertunda")
                    .message("Pupuk tertunda %d hari karena AI menilai tidak perlu siram. Periksa kondisi tanah."
                            .formatted(days))
                    .source(AlertSource.SYSTEM)
                    .metadata(metadata)
                    .build());
        }
    }

    /** Hanya masalah form pupuk; field {@code irrigation.*} tidak dipakai. */
    private static String fertilizationProblems(AiInputsResponse inputs) {
        List<String> problems = inputs.problems().stream()
                .filter(problem -> problem.startsWith("fertilization."))
                .toList();
        return String.join("; ", problems.isEmpty() ? inputs.problems() : problems);
    }

    /** Hanya masalah EC/pH; field AI lain tidak dibutuhkan takaran manual. */
    private static String tankProblems(AiInputsResponse inputs, List<String> missing) {
        List<String> problems = inputs.problems().stream()
                .filter(problem -> missing.stream().anyMatch(f -> problem.startsWith("fertilization." + f + " ")))
                .toList();
        return problems.isEmpty() ? "Missing " + String.join(", ", missing) : String.join("; ", problems);
    }

    /** Menjalankan langkah yang sudah waktunya. Mengembalikan sesi siram yang menunggu bila pemupukan selesai. */
    public Optional<Irrigate> advance(Instant now) {
        Optional<FertilizationRun> active = repository.findFirstByStepIsNotNull();
        if (active.isEmpty()) {
            return Optional.empty();
        }
        FertilizationRun run = active.get();
        if (run.getNextActionAt() != null && now.isBefore(run.getNextActionAt())) {
            return Optional.empty();
        }
        if (run.getNextActionAt() != null && Duration.between(run.getNextActionAt(), now).compareTo(properties.grace()) > 0) {
            return Optional.of(backendWasDown(run, now));
        }
        Optional<Pumps> pumps = pumps();
        // Langkah berdurasi 0 dilewati dalam putaran yang sama.
        for (int i = 0; i < FertilizationRun.Step.values().length && run.getStep() != null; i++) {
            if (run.getNextActionAt() != null && now.isBefore(run.getNextActionAt())) {
                break;
            }
            Gate gate = gate(run, now);
            if (gate.kind() == Gate.Kind.WAIT) {
                break;
            }
            if (gate.kind() == Gate.Kind.FAILED) {
                // Edge menolak perintah sebelumnya, atau pompa sebelumnya tidak melapor OFF.
                run = abort(run, now, gate.reasonCode(), gate.message(), pumps.map(Pumps::stirrer).orElse(null));
                continue;
            }
            switch (run.getStep()) {
                case PHOSPHORUS -> {
                    if (pumps.isEmpty()) {
                        run = abort(run, now, PUMP_UNAVAILABLE, "Dosing pump disappeared during the run", null);
                    } else {
                        run = dose(run, now, pumps.get().phosphorus(), run.getPhosphorusSeconds(),
                                FertilizationRun.Step.POTASSIUM, pumps.get().stirrer());
                    }
                }
                case POTASSIUM -> {
                    if (pumps.isEmpty()) {
                        run = abort(run, now, PUMP_UNAVAILABLE, "Dosing pump disappeared during the run", null);
                    } else {
                        run = dose(run, now, pumps.get().potassium(), run.getPotassiumSeconds(),
                                FertilizationRun.Step.MIXING, pumps.get().stirrer());
                    }
                }
                case MIXING -> {
                    run.setStatus(FertilizationRun.Status.DONE);
                    run.setFinishedAt(now);
                    run.setStep(null);
                    run.setNextActionAt(null);
                    run = repository.save(run);
                    log.info("Fertilization {} done: N {} s, P {} s, K {} s", run.getId(), run.getNitrogenSeconds(),
                            run.getPhosphorusSeconds(), run.getPotassiumSeconds());
                    return Optional.of(new Irrigate(run.getIrrigationScheduleId(), run.getRunDate(), false));
                }
                case IRRIGATE -> {
                    run.setStep(null);
                    run.setNextActionAt(null);
                    if (run.getFinishedAt() == null) {
                        run.setFinishedAt(now);
                    }
                    run = repository.save(run);
                    return Optional.of(new Irrigate(run.getIrrigationScheduleId(), run.getRunDate(), false));
                }
            }
        }
        return Optional.empty();
    }

    /** Boleh lanjut ke langkah berikutnya? */
    record Gate(Kind kind, String reasonCode, String message) {
        enum Kind {
            READY,
            WAIT,
            FAILED
        }

        static final Gate READY = new Gate(Kind.READY, null, null);
        static final Gate WAIT = new Gate(Kind.WAIT, null, null);

        static Gate failed(String reasonCode, String message) {
            return new Gate(Kind.FAILED, reasonCode, message);
        }
    }

    /** Edge hanya mengizinkan satu pompa dosing menyala, dan menolak pompa siram selama aduk/dosing ON; penolakannya
     * baru datang lewat ACK. Jadi langkah berikutnya menunggu perintah sebelumnya di-ACK dan aktuatornya OFF.
     * Lewat {@code step-timeout}: dosing dihentikan, siram tetap dicoba. */
    Gate gate(FertilizationRun run, Instant now) {
        boolean overdue = run.getNextActionAt() != null
                && Duration.between(run.getNextActionAt(), now).compareTo(properties.stepTimeout()) > 0;
        boolean dosing = run.getStatus() == FertilizationRun.Status.IN_PROGRESS;
        if (dosing) {
            Gate stirrer = ack(run.getStirrerCommandUid(), properties.actuators().stirrer(), overdue);
            if (stirrer.kind() == Gate.Kind.FAILED) {
                return stirrer;
            }
        }
        FertilizationRun.Step step = run.getStep();
        if (dosing && step != FertilizationRun.Step.IRRIGATE) {
            String previousUid;
            String previousCode;
            switch (step) {
                case PHOSPHORUS -> {
                    previousUid = run.getNitrogenCommandUid();
                    previousCode = properties.actuators().nitrogen();
                }
                case POTASSIUM -> {
                    previousUid = run.getPhosphorusCommandUid();
                    previousCode = properties.actuators().phosphorus();
                }
                default -> {
                    previousUid = run.getPotassiumCommandUid();
                    previousCode = properties.actuators().potassium();
                }
            }
            Gate previous = ack(previousUid, previousCode, overdue);
            if (previous.kind() == Gate.Kind.FAILED && isRefusal(previous)) {
                // Pompa tidak menuang, jadi tidak dihitung sudah dosing.
                forget(run, step);
            }
            if (previous.kind() != Gate.Kind.READY) {
                return previous;
            }
            if (previousUid != null && active(previousCode)) {
                return overdue
                        ? Gate.failed("PREVIOUS_PUMP_STILL_ON", "%s still reports ON".formatted(previousCode))
                        : Gate.WAIT;
            }
        }
        if (step == FertilizationRun.Step.MIXING || step == FertilizationRun.Step.IRRIGATE) {
            // Siram menunggu aduk OFF; lewat step-timeout tetap dicoba, penolakannya dicatat runner siram.
            if (active(properties.actuators().stirrer()) && !overdue) {
                return Gate.WAIT;
            }
        }
        return Gate.READY;
    }

    /** Status ACK perintah {@code uid}; null = pompa tidak dinyalakan (0 detik). */
    private Gate ack(String uid, String actuatorCode, boolean overdue) {
        if (uid == null) {
            return Gate.READY;
        }
        ActuatorCommandResponse command;
        try {
            command = commandService.byUid(uid);
        } catch (ApiException ex) {
            return Gate.failed("COMMAND_NOT_FOUND", "Command %s of %s not found".formatted(uid, actuatorCode));
        }
        return switch (command.status()) {
            case EXECUTED -> Gate.READY;
            case FAILED, CANCELLED -> Gate.failed(
                    command.failureCode() != null ? command.failureCode() : "DEVICE_REFUSED",
                    "%s %s (command %s): %s".formatted(actuatorCode, command.status(), uid, command.errorMessage()));
            default -> overdue
                    ? Gate.failed("NO_ACK", "%s did not acknowledge command %s".formatted(actuatorCode, uid))
                    : Gate.WAIT;
        };
    }

    /** Pompa pasti ditolak menyala, bukan ACK yang hilang. */
    private static boolean isRefusal(Gate gate) {
        return !"NO_ACK".equals(gate.reasonCode());
    }

    private static void forget(FertilizationRun run, FertilizationRun.Step step) {
        switch (step) {
            case PHOSPHORUS -> run.setNitrogenCommandUid(null);
            case POTASSIUM -> run.setPhosphorusCommandUid(null);
            default -> run.setPotassiumCommandUid(null);
        }
    }

    private boolean active(String actuatorCode) {
        return actuatorRepository.findFirstByCode(actuatorCode)
                .map(Actuator::getCurrentState)
                .filter(state -> state.equalsIgnoreCase("ON"))
                .isPresent();
    }

    /** Tepat satu dari {@code ai} dan {@code manual} terisi. */
    private Decision start(
            Long scheduleId, LocalDate today, Instant now, int interval, AiServiceClient.Dose ai,
            FertilizationDoseService.ManualDose manual, Pumps pumps) {
        FertilizationRun run = new FertilizationRun();
        run.setRunDate(today);
        run.setIrrigationScheduleId(scheduleId);
        run.setIntervalDays(interval);
        run.setStartedAt(now);
        double n;
        double p;
        double k;
        if (manual != null) {
            run.setDoseSource(FertilizationDoseSetting.Mode.MANUAL);
            run.setManualNitrogenMl(manual.nitrogenMl());
            run.setManualPhosphorusMl(manual.phosphorusMl());
            run.setManualPotassiumMl(manual.potassiumMl());
            n = manual.nitrogenSeconds();
            p = manual.phosphorusSeconds();
            k = manual.potassiumSeconds();
        } else {
            run.setDoseSource(FertilizationDoseSetting.Mode.AI);
            run.setAiNitrogenSeconds(decimal(ai.nitrogenSeconds()));
            run.setAiPhosphorusSeconds(decimal(ai.phosphorusSeconds()));
            run.setAiPotassiumSeconds(decimal(ai.potassiumSeconds()));
            n = ai.nitrogenSeconds();
            p = ai.phosphorusSeconds();
            k = ai.potassiumSeconds();
        }
        List<String> capped = new ArrayList<>();
        run.setNitrogenSeconds(seconds("N", n, pumps.nitrogen(), capped));
        run.setPhosphorusSeconds(seconds("P", p, pumps.phosphorus(), capped));
        run.setPotassiumSeconds(seconds("K", k, pumps.potassium(), capped));
        if (!capped.isEmpty()) {
            run.setReasonCode(manual != null ? DOSE_CAPPED : AI_CAPPED);
            run.setMessage("Capped to the pump limit: " + String.join(", ", capped));
        }
        int total = run.getNitrogenSeconds() + run.getPhosphorusSeconds() + run.getPotassiumSeconds();
        if (total == 0) {
            run.setStatus(FertilizationRun.Status.DONE);
            run.setReasonCode(AI_NO_DOSE_NEEDED);
            run.setMessage("AI fuzzy fertilization returned 0 s for N, P and K");
            run.setFinishedAt(now);
            repository.save(run);
            log.info("Fertilization due but the AI asked for no dose");
            return Decision.PROCEED;
        }
        run.setStirrerSeconds(stirrerSeconds(total, pumps.stirrer()));
        run.setStatus(FertilizationRun.Status.IN_PROGRESS);
        run = repository.save(run);

        try {
            run.setStirrerCommandUid(on(pumps.stirrer(), run.getStirrerSeconds()));
        } catch (ApiException ex) {
            run.setStatus(FertilizationRun.Status.FAILED);
            run.setReasonCode(reasonCode(ex));
            run.setMessage(ex.getMessage());
            run.setFinishedAt(now);
            run = repository.save(run);
            raise(run, AlertType.FERTILIZATION_SKIPPED, ex);
            return Decision.PROCEED;
        }
        run.setStep(FertilizationRun.Step.PHOSPHORUS);
        run.setNextActionAt(now);
        run = dose(run, now, pumps.nitrogen(), run.getNitrogenSeconds(), FertilizationRun.Step.PHOSPHORUS,
                pumps.stirrer());
        log.info("Fertilization {} started before watering schedule {} ({} dose): N {} s, P {} s, K {} s, stirrer {} s",
                run.getId(), scheduleId, run.getDoseSource(), run.getNitrogenSeconds(), run.getPhosphorusSeconds(),
                run.getPotassiumSeconds(), run.getStirrerSeconds());
        return Decision.DEFERRED;
    }

    /** Menyalakan satu pompa dosing lalu menjadwalkan {@code next}. Bila gagal: aduk dihentikan, siram setelah jeda. */
    private FertilizationRun dose(
            FertilizationRun run, Instant now, Actuator pump, Integer seconds, FertilizationRun.Step next,
            Actuator stirrer) {
        int s = seconds == null ? 0 : seconds;
        if (s > 0) {
            try {
                String uid = on(pump, s);
                switch (next) {
                    case PHOSPHORUS -> run.setNitrogenCommandUid(uid);
                    case POTASSIUM -> run.setPhosphorusCommandUid(uid);
                    default -> run.setPotassiumCommandUid(uid);
                }
            } catch (ApiException ex) {
                return abort(run, now, reasonCode(ex), ex.getMessage(), stirrer, ex);
            }
        }
        run.setStep(next);
        Instant pumpEnd = now.plusSeconds(s);
        if (next == FertilizationRun.Step.MIXING) {
            // Aduk mati sendiri di akhir durasinya; siram setelah itu + jeda lapor OFF.
            Instant stirrerEnd = run.getStartedAt().plusSeconds(run.getStirrerSeconds());
            Instant end = stirrerEnd.isAfter(pumpEnd) ? stirrerEnd : pumpEnd;
            run.setNextActionAt(end.plus(properties.settle()));
        } else {
            run.setNextActionAt(s > 0 ? pumpEnd.plus(properties.pumpGap()) : now);
        }
        return repository.save(run);
    }

    private FertilizationRun abort(FertilizationRun run, Instant now, String reasonCode, String message, Actuator stirrer) {
        return abort(run, now, reasonCode, message, stirrer, null);
    }

    /** Dosing berhenti: aduk dimatikan, siram tetap jalan setelah jeda. */
    private FertilizationRun abort(
            FertilizationRun run, Instant now, String reasonCode, String message, Actuator stirrer, ApiException cause) {
        boolean partial = run.anyDosed();
        run.setStatus(partial ? FertilizationRun.Status.PARTIAL : FertilizationRun.Status.FAILED);
        run.setReasonCode(reasonCode);
        run.setMessage(message);
        run.setFinishedAt(now);
        run.setStep(FertilizationRun.Step.IRRIGATE);
        run.setNextActionAt(now.plus(properties.settle()));
        if (stirrer != null) {
            try {
                commandService.issueSystemCommand(stirrer.getId(), new ActuatorCommandRequest("OFF", Map.of()));
            } catch (ApiException ex) {
                log.warn("Could not switch the stirrer off after a failed fertilization: {}", ex.getMessage());
            }
        }
        run = repository.save(run);
        raise(run, partial ? AlertType.FERTILIZATION_PARTIAL : AlertType.FERTILIZATION_SKIPPED, cause);
        return run;
    }

    private Irrigate backendWasDown(FertilizationRun run, Instant now) {
        boolean stillDosing = run.getStatus() == FertilizationRun.Status.IN_PROGRESS;
        if (stillDosing) {
            run.setStatus(run.anyDosed() ? FertilizationRun.Status.PARTIAL : FertilizationRun.Status.FAILED);
            run.setReasonCode(BACKEND_DOWN);
            run.setMessage("The backend was not running at step %s; fertilization was not finished".formatted(run.getStep()));
        }
        if (run.getFinishedAt() == null) {
            run.setFinishedAt(now);
        }
        run.setStep(null);
        run.setNextActionAt(null);
        run = repository.save(run);
        log.warn("Fertilization {} was interrupted while the backend was down", run.getId());
        if (stillDosing) {
            raise(run, run.getStatus() == FertilizationRun.Status.PARTIAL
                    ? AlertType.FERTILIZATION_PARTIAL : AlertType.FERTILIZATION_SKIPPED, null);
        }
        return new Irrigate(run.getIrrigationScheduleId(), run.getRunDate(), true);
    }

    /** Pemupukan tidak dimulai; dicatat dan diberi alert sekali per hari per alasan. */
    private void notPoured(
            Long scheduleId, LocalDate today, Instant now, FertilizationRun.Status status, String reasonCode,
            String message, Integer interval) {
        log.warn("Fertilization not started ({}): {}", reasonCode, message);
        if (repository.existsByRunDateAndReasonCode(today, reasonCode)) {
            return;
        }
        FertilizationRun run = new FertilizationRun();
        run.setRunDate(today);
        run.setIrrigationScheduleId(scheduleId);
        run.setIntervalDays(interval);
        run.setStatus(status);
        run.setReasonCode(reasonCode);
        run.setMessage(message);
        run.setStartedAt(now);
        run.setFinishedAt(now);
        run = repository.save(run);
        raise(run, AlertType.FERTILIZATION_SKIPPED, null);
    }

    private void raise(FertilizationRun run, String type, ApiException cause) {
        boolean partial = AlertType.FERTILIZATION_PARTIAL.equals(type);
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("fertilizationRunId", run.getId());
        metadata.put("status", run.getStatus().name());
        metadata.put("reasonCode", run.getReasonCode());
        metadata.put("irrigationScheduleId", run.getIrrigationScheduleId());
        if (cause != null) {
            metadata.put("errorCode", cause.errorCode().name());
            metadata.putAll(cause.details());
        }
        alertService.raise(NewAlert.builder(type, AlertSeverity.WARNING)
                .title(partial ? "Fertilization only partly done" : "Fertilization did not run")
                .message(partial
                        ? "Some nutrients were poured, then fertilization stopped (%s: %s). Counted as fertilized so it is not doubled."
                                .formatted(run.getReasonCode(), run.getMessage())
                        : "Fertilization due today did not run (%s: %s). It is retried at the next watering session."
                                .formatted(run.getReasonCode(), run.getMessage()))
                .source(AlertSource.SYSTEM)
                .metadata(metadata)
                .build());
    }

    private Optional<Pumps> pumps() {
        Optional<Actuator> n = enabled(properties.actuators().nitrogen());
        Optional<Actuator> p = enabled(properties.actuators().phosphorus());
        Optional<Actuator> k = enabled(properties.actuators().potassium());
        Optional<Actuator> stirrer = enabled(properties.actuators().stirrer());
        if (n.isEmpty() || p.isEmpty() || k.isEmpty() || stirrer.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Pumps(n.get(), p.get(), k.get(), stirrer.get()));
    }

    private Optional<Actuator> enabled(String code) {
        return actuatorRepository.findFirstByCode(code).filter(Actuator::isEnabled);
    }

    private String on(Actuator actuator, int seconds) {
        return commandService.issueSystemCommand(
                        actuator.getId(), new ActuatorCommandRequest("ON", Map.of("durationSeconds", seconds)))
                .commandUid();
    }

    /** Lama aduk: semua dosing + jeda antar pompa + selisih pemeriksaan + {@code mix-seconds}, dibatasi pompa aduk. */
    private int stirrerSeconds(int dosingSeconds, Actuator stirrer) {
        long slack = 2 * properties.pumpGap().toSeconds() + 3 * properties.checkInterval().toSeconds();
        long wanted = dosingSeconds + slack + properties.mixSeconds();
        Integer max = stirrer.getMaxRunSeconds();
        return (int) (max != null && wanted > max ? max : wanted);
    }

    private static int seconds(String label, double wanted, Actuator pump, List<String> capped) {
        int s = (int) Math.max(0, Math.round(wanted));
        Integer max = pump.getMaxRunSeconds();
        if (max != null && s > max) {
            capped.add("%s %d s -> %d s".formatted(label, s, max));
            return max;
        }
        return s;
    }

    private static BigDecimal decimal(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    private static String reasonCode(ApiException ex) {
        Object interlock = ex.details().get("interlock");
        return interlock != null ? interlock.toString() : ex.errorCode().name();
    }
}
