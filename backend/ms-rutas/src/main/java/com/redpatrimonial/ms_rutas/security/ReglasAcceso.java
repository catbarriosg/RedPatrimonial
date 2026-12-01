package com.redpatrimonial.ms_rutas.security;

import org.springframework.util.AntPathMatcher;

import java.util.List;
import java.util.Set;

/**
 * Reglas de acceso de ms-rutas.
 * - GET de rutas (listado y detalle): público, los visitantes ven las rutas oficiales sin sesión.
 * - Todo lo demás (crear rutas, salidas, solicitudes, asignaciones, agenda de guías): cualquier usuario con token.
 */
public final class ReglasAcceso {

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    private static final List<String> GET_PUBLICOS = List.of(
            "/api/rutas",
            "/api/rutas/{id:\\d+}"
    );

    private ReglasAcceso() {
    }

    public static boolean esPublica(String metodo, String ruta) {
        return "GET".equalsIgnoreCase(metodo) && GET_PUBLICOS.stream().anyMatch(p -> MATCHER.match(p, ruta));
    }

    /** Roles que pueden usar la ruta; vacío = cualquier usuario con token válido. */
    public static Set<String> rolesPermitidos(String metodo, String ruta) {
        return Set.of();
    }
}
