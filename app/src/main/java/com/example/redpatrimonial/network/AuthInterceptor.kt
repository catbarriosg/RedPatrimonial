package com.example.redpatrimonial.network

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Interceptor de OkHttp: se ejecuta en cada petición a los microservicios.
 * - Si hay sesión, agrega el header "Authorization: Bearer <token>".
 * - Si la petición llevaba token y el backend responde 401, avisa que la sesión expiró.
 *   (Un 401 sin token, como una clave incorrecta en el login, no cierra nada.)
 * Recibe una función que entrega el token (TokenStore::token) para poder probarlo sin Android.
 */
class AuthInterceptor(private val tokenActual: () -> String?) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val token = tokenActual()
        val peticion = if (token != null) {
            chain.request().newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            chain.request()
        }

        val respuesta = chain.proceed(peticion)
        if (respuesta.code == 401 && token != null) {
            SesionEvents.notificarExpirada()
        }
        return respuesta
    }
}
