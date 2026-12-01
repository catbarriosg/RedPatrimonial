package com.example.redpatrimonial.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.redpatrimonial.model.AperturaEspecial
import com.example.redpatrimonial.model.Evento
import com.example.redpatrimonial.model.Recinto
import com.example.redpatrimonial.network.dto.MultimediaApiDto
import com.example.redpatrimonial.repository.EventoRepository
import com.example.redpatrimonial.repository.RecintoRepository
import kotlinx.coroutines.launch

/**
 * Datos de la ficha de un recinto (CU-03 y CU-04): el recinto, sus eventos, sus aperturas especiales
 * y su galería multimedia.
 */
class DetalleViewModel(application: Application) : AndroidViewModel(application) {

    private val recintoRepository = RecintoRepository.crear(application)
    private val eventoRepository = EventoRepository.crear(application)

    var recinto by mutableStateOf<Recinto?>(null)
        private set
    var eventos by mutableStateOf<List<Evento>>(emptyList())
        private set
    var aperturas by mutableStateOf<List<AperturaEspecial>>(emptyList())
        private set

    // Galería del servidor (CU-03). Vacía mientras carga o sin conexión: la ficha muestra imágenes de referencia
    var multimedia by mutableStateOf<List<MultimediaApiDto>>(emptyList())
        private set

    /**
     * Carga los datos del recinto cuyo id llegó por la navegación. La pantalla la llama una vez con LaunchedEffect.
     * Lanza una corrutina por consulta. collect { } recibe cada valor que emite el Flow,
     * así la ficha se actualiza sola si el encargado cambia algo.
     */
    fun cargar(idRecinto: Int) {
        // Actualiza la caché desde ms-recintos; si no hay red, la ficha se muestra con lo guardado
        viewModelScope.launch {
            recintoRepository.refrescar()
            eventoRepository.refrescar()
        }
        // CU-04: aperturas especiales programadas por el encargado (desde cualquier teléfono)
        viewModelScope.launch {
            recintoRepository.refrescarAperturas(idRecinto)
        }
        // CU-03: galería multimedia
        viewModelScope.launch {
            recintoRepository.listarMultimedia(idRecinto).onSuccess { multimedia = it }
        }
        viewModelScope.launch {
            recintoRepository.obtener(idRecinto).collect { recinto = it }
        }
        viewModelScope.launch {
            eventoRepository.listarPorRecinto(idRecinto).collect { eventos = it }
        }
        viewModelScope.launch {
            recintoRepository.listarAperturas(idRecinto).collect { aperturas = it }
        }
    }
}
