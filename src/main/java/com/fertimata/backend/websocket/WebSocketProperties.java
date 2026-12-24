package com.fertimata.backend.websocket;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** {@code allowedOrigins} tidak boleh wildcard di produksi. Matikan {@code requireAuthentication} hanya untuk
 * uji frontend lokal. */
@ConfigurationProperties(prefix = "app.websocket")
public record WebSocketProperties(String endpoint, List<String> allowedOrigins, boolean requireAuthentication) {}
