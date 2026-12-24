package com.fertimata.backend.user;

import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/** OPERATOR (kendali alat, data, dan akun) > VIEWER (hanya baca); hierarkinya di {@code SecurityConfig}.
 * ADMIN dihapus (V23): kelola akun pindah ke OPERATOR. */
public enum Role {
    OPERATOR,
    VIEWER;

    /** Nama peran untuk ekspresi keamanan, satu tempat supaya tidak salah ketik. */
    public static final class Names {
        public static final String OPERATOR = "OPERATOR";
        public static final String VIEWER = "VIEWER";

        private Names() {}
    }

    /** Spring Security meminta awalan {@code ROLE_}. */
    public String authority() {
        return "ROLE_" + name();
    }

    public List<GrantedAuthority> grantedAuthorities() {
        return List.of(new SimpleGrantedAuthority(authority()));
    }
}
