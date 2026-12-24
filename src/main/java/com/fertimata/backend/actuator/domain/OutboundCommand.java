package com.fertimata.backend.actuator.domain;

import java.time.Instant;
import java.util.Map;

/** Isi perintah untuk transport. Bukan entity, karena dikirim di luar transaksi penyimpanan.
 * Alat harus membuang perintah setelah {@code expiresAt}; null bila TTL tidak diatur. */
public record OutboundCommand(
        String commandUid,
        String deviceCode,
        String actuatorCode,
        String commandType,
        Map<String, Object> parameters,
        Instant issuedAt,
        Instant expiresAt) {

    public OutboundCommand expiringAt(Instant expiry) {
        return new OutboundCommand(commandUid, deviceCode, actuatorCode, commandType, parameters, issuedAt, expiry);
    }
}
