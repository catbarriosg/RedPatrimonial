package com.redpatrimonial.ms_usuarios.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * Genera y valida los tokens JWT (HS256) que comparten los tres microservicios.
 * El secreto viene de la propiedad jwt.secret (variable de entorno JWT_SECRET) y debe ser
 * el mismo en los tres servicios, con al menos 32 caracteres.
 * Claims: sub = id del usuario, rol = nombre del rol.
 * Este archivo es igual en ms-recintos, ms-usuarios y ms-rutas (solo cambia el package).
 */
@Component
public class JwtUtil {

    private final SecretKey clave;
    private final long expiracionMs;

    public JwtUtil(@Value("${jwt.secret}") String secreto,
                   @Value("${jwt.expiracion-horas:8}") long expiracionHoras) {
        this.clave = Keys.hmacShaKeyFor(secreto.getBytes(StandardCharsets.UTF_8));
        this.expiracionMs = expiracionHoras * 60 * 60 * 1000;
    }

    public String generar(Long idUsuario, String rol) {
        Date ahora = new Date();
        return Jwts.builder()
                .subject(String.valueOf(idUsuario))
                .claim("rol", rol)
                .issuedAt(ahora)
                .expiration(new Date(ahora.getTime() + expiracionMs))
                .signWith(clave)
                .compact();
    }

    /**
     * Devuelve los claims si el token es válido y no ha expirado.
     * Lanza JwtException (o IllegalArgumentException si viene vacío) en caso contrario.
     */
    public Claims validar(String token) throws JwtException {
        return Jwts.parser()
                .verifyWith(clave)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
