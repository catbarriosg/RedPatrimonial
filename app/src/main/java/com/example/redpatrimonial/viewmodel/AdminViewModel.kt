package com.example.redpatrimonial.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.redpatrimonial.model.EventoConRecinto
import com.example.redpatrimonial.model.Recinto
import com.example.redpatrimonial.model.Rol
import com.example.redpatrimonial.model.Usuario
import com.example.redpatrimonial.network.mensajeParaUsuario
import com.example.redpatrimonial.repository.EventoRepository
import com.example.redpatrimonial.repository.RecintoRepository
import com.example.redpatrimonial.repository.UsuarioRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Administración de la red: registrar nodos (CU-24) y moderar publicaciones (CU-25).
 * Usa repositorios de las dos personas: recintos y eventos (A) y usuarios (B, para listar encargados).
 */
class AdminViewModel(application: Application) : AndroidViewModel(application) {

    private val recintoRepository = RecintoRepository.crear(application)
    private val eventoRepository = EventoRepository.crear(application)
    private val usuarioRepository = UsuarioRepository.crear(application)

    init {
        // La moderación necesita también los eventos ocultos (/api/eventos/todos, con token).
        // Si no hay token o red, falla y la pantalla sigue con la caché de Room.
        viewModelScope.launch {
            recintoRepository.refrescar()
            eventoRepository.refrescar(incluirOcultos = true)
        }
    }

    val recintos: StateFlow<List<Recinto>> =
        recintoRepository.listar().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val eventos: StateFlow<List<EventoConRecinto>> =
        eventoRepository.listarTodos().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val encargados: StateFlow<List<Usuario>> =
        usuarioRepository.listarPorRol(Rol.ENCARGADO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tiposRecinto = listOf("Iglesia", "Catedral", "Basílica", "Capilla", "Santuario", "Museo", "Colegio", "Archivo")

    // Formulario: registrar nodo
    var nombre by mutableStateOf("")
    var tipo by mutableStateOf("Iglesia")
    var comuna by mutableStateOf("")
    var direccion by mutableStateOf("")
    var latitud by mutableStateOf("")
    var longitud by mutableStateOf("")
    var siglo by mutableStateOf("")
    var resena by mutableStateOf("")
    var idEncargado by mutableStateOf<Int?>(null)

    var mensajeError by mutableStateOf<String?>(null)
        private set

    // true mientras se espera la respuesta del servidor; la pantalla desactiva el botón
    var guardando by mutableStateOf(false)
        private set

    /**
     * CU-24: valida y registra un recinto nuevo en ms-recintos. Si el servidor lo acepta llama a onExito.
     * replace(",", ".") acepta coordenadas escritas con coma; toDoubleOrNull devuelve null si no es un número.
     * "lat !in -90.0..90.0" revisa que el número esté fuera del rango permitido.
     * Si la comuna no existe en el servidor, se crea.
     */
    fun registrarNodo(onExito: () -> Unit) {
        val lat = latitud.replace(",", ".").toDoubleOrNull()
        val lng = longitud.replace(",", ".").toDoubleOrNull()
        when {
            nombre.isBlank() || comuna.isBlank() || direccion.isBlank() ->
                mensajeError = "Nombre, comuna y dirección son obligatorios"
            lat == null || lng == null || lat !in -90.0..90.0 || lng !in -180.0..180.0 ->
                mensajeError = "Las coordenadas deben ser números válidos, por ejemplo -33.4378 y -70.6504"
            resena.isBlank() ->
                mensajeError = "Agrega una reseña histórica"
            else -> {
                val nuevo = Recinto(
                    nombre = nombre.trim(),
                    tipo = tipo,
                    comuna = comuna.trim(),
                    direccion = direccion.trim(),
                    latitud = lat,
                    longitud = lng,
                    categoria = "Nodo de la red",
                    estilo = "Sin información",
                    siglo = siglo.trim().ifBlank { "—" },
                    resenaHistorica = resena.trim(),
                    horarioSemana = "Por definir",
                    horarioSabado = "Por definir",
                    horarioDomingo = "Por definir",
                    idEncargado = idEncargado
                )
                guardando = true
                mensajeError = null
                viewModelScope.launch {
                    val resultado = recintoRepository.registrar(nuevo)
                    guardando = false
                    resultado
                        .onSuccess { onExito() }
                        .onFailure { mensajeError = it.mensajeParaUsuario() }
                }
            }
        }
    }

    /**
     * CU-25: muestra u oculta un evento. Se llama al mover el interruptor.
     * Si el servidor lo rechaza, el interruptor no cambia (Room queda igual) y se muestra el motivo.
     */
    fun cambiarVisibilidad(idEvento: Int, visible: Boolean) {
        mensajeError = null
        viewModelScope.launch {
            eventoRepository.cambiarVisibilidad(idEvento, visible)
                .onFailure { mensajeError = it.mensajeParaUsuario() }
        }
    }
}
