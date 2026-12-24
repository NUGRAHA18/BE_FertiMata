package com.fertimata.backend.actuator.safety;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Locale;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Interlock berbasis konfigurasi (tipe aktuator dan nama perintah); bawaannya tidak membatasi apa pun.
 * Hanya perintah aktivasi yang ditolak, STOP tidak pernah. {@code commandTtl} null = tanpa kedaluwarsa. */
@ConfigurationProperties(prefix = "app.actuator.safety")
public record ActuatorSafetyProperties(
        List<String> activatingCommands,
        String durationParameter,
        List<String> timedTypes,
        List<String> blockedOnBackupPowerTypes,
        List<List<String>> exclusiveTypeGroups,
        List<String> activeStates,
        boolean refuseWhenDeviceOffline,
        Duration commandTtl,
        List<BlockedWhileActive> blockedWhileActive,
        List<SignalInterlock> signalInterlocks) {

    public ActuatorSafetyProperties {
        activatingCommands = normalise(activatingCommands, List.of("ON"));
        durationParameter = durationParameter == null || durationParameter.isBlank()
                ? "durationSeconds"
                : durationParameter.trim();
        timedTypes = normalise(timedTypes, List.of());
        blockedOnBackupPowerTypes = normalise(blockedOnBackupPowerTypes, List.of());
        exclusiveTypeGroups = exclusiveTypeGroups == null
                ? List.of()
                : exclusiveTypeGroups.stream().map(group -> normalise(group, List.of())).toList();
        activeStates = normalise(activeStates, List.of("ON"));
        blockedWhileActive = blockedWhileActive == null
                ? List.of()
                : blockedWhileActive.stream().filter(Objects::nonNull).toList();
        signalInterlocks = signalInterlocks == null
                ? List.of()
                : signalInterlocks.stream().filter(Objects::nonNull).toList();
    }

    /** Semua guard tidak aktif; dipakai bila tidak ada konfigurasi, mis. di unit test. */
    public static ActuatorSafetyProperties inert() {
        return new ActuatorSafetyProperties(null, null, null, null, null, null, false, null, null, null);
    }

    public boolean isActivating(String command) {
        return command != null && activatingCommands.contains(key(command));
    }

    public boolean isActiveState(String state) {
        return state != null && activeStates.contains(key(state));
    }

    static boolean contains(List<String> values, String candidate) {
        return candidate != null && values.contains(key(candidate));
    }

    static String key(String value) {
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private static List<String> normalise(List<String> values, List<String> fallback) {
        if (values == null) {
            return fallback;
        }
        return values.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(ActuatorSafetyProperties::key)
                .toList();
    }

    /** {@code types} ditolak selama salah satu {@code whileActive} berjalan (satu arah). */
    public record BlockedWhileActive(List<String> types, List<String> whileActive) {

        public BlockedWhileActive {
            types = normalise(types, List.of());
            whileActive = normalise(whileActive, List.of());
        }
    }

    /** {@code blockedTypes} ditolak kecuali {@code device}/{@code metricKey} bernilai salah satu {@code okValues}
     * (1.000 cocok dengan "1"). Bacaan hilang atau lebih tua dari {@code maxAge} (null = bebas) dianggap tidak OK. */
    public record SignalInterlock(
            String name,
            String device,
            String metricKey,
            List<String> okValues,
            Duration maxAge,
            List<String> blockedTypes) {

        public SignalInterlock {
            name = name == null || name.isBlank() ? "SIGNAL" : key(name);
            okValues = normalise(okValues, List.of());
            blockedTypes = normalise(blockedTypes, List.of());
        }
    }
}
