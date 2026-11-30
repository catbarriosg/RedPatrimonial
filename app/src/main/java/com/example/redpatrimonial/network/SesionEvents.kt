package com.example.redpatrimonial.network

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Avisos de sesión que vienen de la capa de red hacia la interfaz.
 * Cuando el backend responde 401 a una petición que llevaba token (token vencido o inválido),
 * AuthInterceptor emite "expirada" y SesionViewModel cierra la sesión y vuelve al login.
 */
object SesionEvents {

    // extraBufferCapacity = 1 permite emitir con tryEmit desde el hilo de OkHttp sin suspender
    private val _expirada = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val expirada: SharedFlow<Unit> = _expirada.asSharedFlow()

    fun notificarExpirada() {
        _expirada.tryEmit(Unit)
    }
}
