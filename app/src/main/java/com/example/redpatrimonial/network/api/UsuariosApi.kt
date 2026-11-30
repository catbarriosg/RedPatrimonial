package com.example.redpatrimonial.network.api

import com.example.redpatrimonial.network.dto.LoginApiDto
import com.example.redpatrimonial.network.dto.SesionApiDto
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * Endpoints de ms-usuarios (puerto 8082).
 */
interface UsuariosApi {

    // Público: devuelve los datos del usuario y el token JWT. Clave incorrecta: 401
    @POST("api/auth/login")
    suspend fun login(@Body datos: LoginApiDto): SesionApiDto
}
