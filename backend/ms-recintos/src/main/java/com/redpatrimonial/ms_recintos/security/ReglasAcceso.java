package com.redpatrimonial.ms_recintos.security;

import org.springframework.util.AntPathMatcher;

import java.util.List;
import java.util.Set;

/**
 * Reglas de acceso de ms-recintos.
 * - Catálogo público (GET): lo usan los visitantes sin iniciar sesión, y ms-rutas para pedir coordenadas.
 *   Incluye horarios, multimedia y aperturas especiales (CU-03 y CU-04).
 * - Lecturas internas (historial, moderación, recintos de un encargado, todos los eventos): cualquier usuario con token.
 * - Escrituras: ENCARGADO o ADMIN; crear/borrar recintos, catálogos y moderar eventos: solo ADMIN.
 */
public final class ReglasAcceso {

    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    private static final Set<String> CUALQUIER_ROL = Set.of();
    private static final Set<String> ENCARGADO_O_ADMIN = Set.of("ENCARGADO", "ADMIN");
    private static final Set<String> SOLO_ADMIN = Set.of("ADMIN");

    private static final List<String> GET_PUBLICOS = List.of(
            "/api/recintos",
            "/api/recintos/{id:\\d+}",
            "/api/recintos/{id:\\d+}/horarios",
            "/api/recintos/{id:\\d+}/multimedia",
            "/api/recintos/{id:\\d+}/aperturas",
            "/api/eventos",
            "/api/eventos/cercanos",
            "/api/eventos/{id:\\d+}",
            "/api/eventos/recinto/{id:\\d+}",
            "/api/comunas",
            "/api/tipos-recinto"
    );

    private ReglasAcceso() {
    }

    public static boolean esPublica(String metodo, String ruta) {
        return "GET".equalsIgnoreCase(metodo) && coincide(GET_PUBLICOS, ruta);
    }

    /** Roles que pueden usar la ruta; vacío = cualquier usuario con token válido. */
    public static Set<String> rolesPermitidos(String metodo, String ruta) {
        if ("GET".equalsIgnoreCase(metodo)) {
            return CUALQUIER_ROL;
        }
        if (("POST".equalsIgnoreCase(metodo) && ruta.equals("/api/recintos"))
                || ("DELETE".equalsIgnoreCase(metodo) && MATCHER.match("/api/recintos/{id}", ruta))
                || ruta.equals("/api/comunas")
                || ruta.equals("/api/tipos-recinto")
                || MATCHER.match("/api/eventos/{id}/moderacion", ruta)) {
            return SOLO_ADMIN;
        }
        return ENCARGADO_O_ADMIN;
    }

    private static boolean coincide(List<String> patrones, String ruta) {
        return patrones.stream().anyMatch(p -> MATCHER.match(p, ruta));
    }
}
