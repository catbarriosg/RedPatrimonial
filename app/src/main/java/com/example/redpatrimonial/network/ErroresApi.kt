package com.example.redpatrimonial.network

import com.google.gson.JsonParser
import retrofit2.HttpException
import java.io.IOException

/**
 * Error que la app muestra tal cual al usuario (por ejemplo, "Inicia sesión para guardar cambios").
 */
class ErrorApp(mensaje: String) : Exception(mensaje)

/**
 * Traduce cualquier error de red a un mensaje para mostrar en pantalla.
 * - Sin conexión o servidor caído (IOException): aviso de conexión.
 * - Error HTTP: usa el "mensaje" (y los "detalles" de validación) que manda el backend
 *   en su formato {timestamp, estado, mensaje, detalles}; si no viene, un texto según el código.
 */
fun Throwable.mensajeParaUsuario(): String = when (this) {
    is ErrorApp -> message.orEmpty()
    is HttpException -> mensajeHttp(code(), runCatching { response()?.errorBody()?.string() }.getOrNull())
    is IOException -> "No hay conexión con el servidor. Revisa tu red e inténtalo de nuevo."
    else -> "Ocurrió un error inesperado."
}

/** Separada para poder probarla sin Retrofit. */
fun mensajeHttp(codigo: Int, cuerpo: String?): String {
    val delBackend = runCatching {
        val json = JsonParser.parseString(cuerpo.orEmpty()).asJsonObject
        val mensaje = json.get("mensaje")?.asString
        val detalles = json.getAsJsonObject("detalles")?.entrySet()?.joinToString(". ") { it.value.asString }
        listOfNotNull(mensaje, detalles?.takeIf { it.isNotBlank() }).joinToString(": ")
    }.getOrNull()
    if (!delBackend.isNullOrBlank()) return delBackend
    return when (codigo) {
        401 -> "Tu sesión no es válida o expiró. Vuelve a iniciar sesión."
        403 -> "Tu rol no tiene permiso para esta acción."
        404 -> "El recurso no existe en el servidor."
        503 -> "El servicio no está disponible en este momento."
        else -> "El servidor respondió con un error ($codigo)."
    }
}
