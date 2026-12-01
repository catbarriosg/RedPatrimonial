package com.redpatrimonial.ms_usuarios.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Set;

/**
 * Revisa el header "Authorization: Bearer <token>" en cada petición a /api/**.
 * - Rutas públicas (ver ReglasAcceso): pasan sin token.
 * - Sin token o con token inválido/expirado: 401.
 * - Token válido pero rol no permitido: 403.
 * Si pasa, deja el id y el rol del usuario como atributos de la petición
 * (ATRIBUTO_ID_USUARIO / ATRIBUTO_ROL) por si un controlador los necesita.
 * Este archivo es igual en los tres microservicios (solo cambia el package).
 */
@Component
public class JwtFilter extends OncePerRequestFilter {

    public static final String ATRIBUTO_ID_USUARIO = "idUsuario";
    public static final String ATRIBUTO_ROL = "rol";

    private static final Logger log = LoggerFactory.getLogger(JwtFilter.class);
    private static final String PREFIJO = "Bearer ";

    private final JwtUtil jwtUtil;

    public JwtFilter(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // Swagger, actuator, etc. quedan fuera; el preflight CORS (OPTIONS) también
        return !request.getRequestURI().startsWith("/api/")
                || "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String metodo = request.getMethod();
        String ruta = request.getRequestURI();

        if (ReglasAcceso.esPublica(metodo, ruta)) {
            chain.doFilter(request, response);
            return;
        }

        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith(PREFIJO)) {
            responderError(response, HttpStatus.UNAUTHORIZED, "TOKEN_REQUERIDO", "Debe iniciar sesión para usar este recurso");
            return;
        }

        Claims claims;
        try {
            claims = jwtUtil.validar(header.substring(PREFIJO.length()).trim());
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("[JwtFilter] Token inválido en {} {}: {}", metodo, ruta, e.getMessage());
            responderError(response, HttpStatus.UNAUTHORIZED, "TOKEN_INVALIDO", "La sesión no es válida o expiró");
            return;
        }

        String rol = claims.get("rol", String.class);
        Set<String> permitidos = ReglasAcceso.rolesPermitidos(metodo, ruta);
        if (!permitidos.isEmpty() && (rol == null || !permitidos.contains(rol))) {
            log.warn("[JwtFilter] Rol {} sin permiso para {} {}", rol, metodo, ruta);
            responderError(response, HttpStatus.FORBIDDEN, "SIN_PERMISO", "Su rol no tiene permiso para esta acción");
            return;
        }

        request.setAttribute(ATRIBUTO_ID_USUARIO, Long.valueOf(claims.getSubject()));
        request.setAttribute(ATRIBUTO_ROL, rol);
        chain.doFilter(request, response);
    }

    // Mismo formato que GlobalExceptionHandler: {timestamp, estado, mensaje}
    private void responderError(HttpServletResponse response, HttpStatus status, String estado, String mensaje)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(String.format(
                "{\"timestamp\":\"%s\",\"estado\":\"%s\",\"mensaje\":\"%s\"}",
                LocalDateTime.now(), estado, mensaje));
    }
}
