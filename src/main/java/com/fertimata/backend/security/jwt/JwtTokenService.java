package com.fertimata.backend.security.jwt;

import com.fertimata.backend.security.auth.AppUserDetails;
import com.fertimata.backend.security.config.JwtProperties;
import java.time.Instant;
import java.util.List;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Hanya menerbitkan token akses; pemeriksaannya dilakukan resource server Spring Security. */

@Service
public class JwtTokenService {

    /** Id akun, supaya audit tidak perlu query tambahan. */
    public static final String CLAIM_USER_ID = "uid";

    /** Nama peran, dibaca {@code JwtRoleConverter}. */
    public static final String CLAIM_ROLES = "roles";

    private final JwtEncoder jwtEncoder;
    private final JwtProperties properties;

    public JwtTokenService(JwtEncoder jwtEncoder, JwtProperties properties) {
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
    }

    public IssuedToken issue(AppUserDetails user) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(properties.accessTokenTtl());

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .subject(user.getUsername())
                .claim(CLAIM_USER_ID, user.userId())
                .claim(CLAIM_ROLES, List.of(user.role().name()))
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(token, expiresAt, properties.accessTokenTtl().toSeconds());
    }

    /** Token akses yang baru dibuat; nilai mentah dikirim ke klien hanya sekali. */
    public record IssuedToken(String value, Instant expiresAt, long expiresInSeconds) {}
}
