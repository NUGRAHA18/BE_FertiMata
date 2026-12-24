package com.fertimata.backend.config;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Device tanpa kabar selama {@code offlineTimeout} dianggap OFFLINE. {@code autoRegister} untuk uji, false di produksi.
 * TODO(hardware): isi beberapa kali interval heartbeat edge. */
@Validated
@ConfigurationProperties(prefix = "app.device")
public record DeviceProperties(
        @NotNull Duration offlineTimeout, @NotNull Duration livenessCheckInterval, boolean autoRegister) {}
