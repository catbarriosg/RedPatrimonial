package com.example.redpatrimonial.network.dto

import com.example.redpatrimonial.model.Rol
import com.example.redpatrimonial.model.Usuario
import com.example.redpatrimonial.network.SesionGuardada

data class LoginApiDto(
    val email: String,
    val password: String
)

// Respuesta de POST /api/auth/login
data class SesionApiDto(
    val id: Long?,
    val nombre: String?,
    val email: String?,
    val rol: String?,
    val token: String?
)

/** Convierte la respuesta del login en la sesión que se guarda en DataStore. */
fun SesionApiDto.aSesionGuardada(institucion: String = ""): SesionGuardada = SesionGuardada(
    id = requireNotNull(id) { "Sesión sin id" }.toInt(),
    nombre = nombre.orEmpty(),
    mail = email.orEmpty(),
    rol = rol.orEmpty(),
    institucion = institucion,
    token = requireNotNull(token) { "El backend no devolvió token" }
)

/**
 * Sesión guardada -> Usuario que usan las pantallas. La contraseña no se guarda en el teléfono.
 * Devuelve null si el rol guardado no existe (por ejemplo, datos de una versión anterior).
 */
fun SesionGuardada.aUsuario(): Usuario? {
    val rolUsuario = Rol.entries.firstOrNull { it.name == rol } ?: return null
    return Usuario(id = id, nombre = nombre, mail = mail, pass = "", rol = rolUsuario, institucion = institucion)
}
