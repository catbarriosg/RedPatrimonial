package com.example.redpatrimonial.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.redpatrimonial.model.Usuario
import com.example.redpatrimonial.network.SesionEvents
import com.example.redpatrimonial.repository.UsuarioRepository
import kotlinx.coroutines.launch

/**
 * Guarda el usuario con sesión iniciada. El visitante navega sin sesión (usuario = null).
 * Se crea una sola vez en AppNavigation y se pasa a las pantallas que lo necesitan.
 * - mutableStateOf crea un estado observable: cuando cambia, Compose redibuja lo que lo usa.
 * - "by" (delegado) permite leer y escribir usuario directamente, sin .value.
 * - private set: solo este ViewModel puede cambiarlo; las pantallas solo lo leen.
 * - Al crearse restaura la sesión guardada en DataStore, así no hay que entrar cada vez que se abre la app.
 * - Escucha SesionEvents.expirada: si el backend rechaza el token (401), cierra la sesión.
 */
class SesionViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = UsuarioRepository.crear(application)

    var usuario by mutableStateOf<Usuario?>(null)
        private set

    // true si se entró sin conexión: se puede ver todo, pero no guardar cambios en el servidor
    var soloLectura by mutableStateOf(false)
        private set

    // true mientras se lee la sesión guardada al abrir la app
    var restaurando by mutableStateOf(true)
        private set

    // true cuando la sesión se cerró porque el token venció; la navegación lleva al login y lo avisa
    var sesionExpirada by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            // Si ya se inició sesión mientras se restauraba, no se pisa
            if (usuario == null) {
                usuario = repository.sesionGuardada()
            }
            restaurando = false
        }
        viewModelScope.launch {
            SesionEvents.expirada.collect {
                if (usuario != null && !soloLectura) {
                    cerrar()
                    sesionExpirada = true
                }
            }
        }
    }

    /**
     * Guarda el usuario que validó el login. El token ya quedó guardado en el repositorio.
     */
    fun iniciar(usuarioValidado: Usuario, sinConexion: Boolean = false) {
        usuario = usuarioValidado
        soloLectura = sinConexion
        sesionExpirada = false
    }

    /**
     * Borra el usuario y el token: la app vuelve a modo visitante.
     */
    fun cerrar() {
        usuario = null
        soloLectura = false
        viewModelScope.launch { repository.cerrarSesion() }
    }
}
