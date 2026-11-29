package com.redpatrimonial.ms_usuarios.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;

// Respuesta del login: lo que la app necesita para mostrar el panel según el rol,
// más el token JWT que debe enviar en "Authorization: Bearer <token>"
@Data
@AllArgsConstructor
public class SesionDTO {
    private Long id;
    private String nombre;
    private String email;
    private String rol;
    private String token;
}
