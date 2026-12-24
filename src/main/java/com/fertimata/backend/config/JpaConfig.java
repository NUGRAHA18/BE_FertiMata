package com.fertimata.backend.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/** Mengaktifkan pengisian otomatis waktu dibuat/diubah. */
@Configuration
@EnableJpaAuditing
public class JpaConfig {}
