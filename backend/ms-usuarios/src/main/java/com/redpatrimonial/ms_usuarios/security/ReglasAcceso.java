package com.redpatrimonial.ms_usuarios.security;

import org.springframework.util.AntPathMatcher;

import java.util.Set;

/**
 * Reglas de acceso de ms-usuarios.
 * - POST /api/auth/login: público (es donde se obtiene el token).
 * - Gestión de usuarios (/api/usuarios/**): solo ADMIN.
 * - Roles y perfiles de docentes/guías: cualquier usuario con token.
 */
public final class ReglasAcceso {

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    private ReglasAcceso() {
    }

    public static boolean esPublica(String metodo, String ruta) {
        return "POST".equalsIgnoreCase(metodo) && ruta.equals("/api/auth/login");
    }

    /** Roles que pueden usar la ruta; vacío = cualquier usuario con token válido. */
    public static Set<String> rolesPermitidos(String metodo, String ruta) {
        if (MATCHER.match("/api/usuarios/**", ruta)) {
            return Set.of("ADMIN");
        }
        return Set.of();
    }
}
