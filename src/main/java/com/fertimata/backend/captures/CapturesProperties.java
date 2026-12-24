package com.fertimata.backend.captures;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Foto trolley (keputusan D7) yang ditulis edge ke {@code <root>/YYYY-MM-DD/...png}, disajikan di {@link #URL_PREFIX}.
 * {@code directory} kosong = mati. Foto tidak pernah berubah, jadi boleh di-cache. */
@ConfigurationProperties(prefix = "app.captures")
public record CapturesProperties(String directory, Duration cacheMaxAge) {

    public static final String URL_PREFIX = "/captures";

    public CapturesProperties {
        directory = directory == null || directory.isBlank() ? null : directory.trim();
        cacheMaxAge = cacheMaxAge == null ? Duration.ofDays(1) : cacheMaxAge;
    }

    public boolean enabled() {
        return directory != null;
    }
}
