package com.fertimata.backend.mqtt.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;

/** ACK alat, penentu EXECUTED atau FAILED; {@code commandUid} dari perintah yang dikirim. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CommandAckPayload(
        String commandUid, Boolean success, String actuatorState, Instant executedAt, String errorMessage) {}
