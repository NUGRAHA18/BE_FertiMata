package com.fertimata.backend.actuator.safety;

/** Satu interlock sebelum perintah dicatat dan dikirim. Lempar {@code InvalidCommandException} bila permintaan salah,
 * {@link SafetyInterlockException} bila kondisi alat melarang. Semua bean guard dipakai otomatis. */
public interface CommandGuard {

    void check(CommandContext context);
}
