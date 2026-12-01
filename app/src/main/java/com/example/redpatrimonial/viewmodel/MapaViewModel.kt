package com.example.redpatrimonial.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.redpatrimonial.model.Recinto
import com.example.redpatrimonial.repository.EventoRepository
import com.example.redpatrimonial.repository.RecintoRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Estado de la pantalla del mapa (CU-01): lista de recintos y recinto seleccionado.
 * idSeleccionado es el recinto que se tocó en el mapa; se muestra en la tarjeta inferior.
 */
class MapaViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = RecintoRepository.crear(application)
    private val eventoRepository = EventoRepository.crear(application)

    // true si no se pudo actualizar desde el servidor: la pantalla sigue con los datos guardados en Room
    var avisoSinConexion by mutableStateOf(false)
        private set

    init {
        refrescar()
    }

    /**
     * Pide al repositorio los datos actualizados de ms-recintos. Room avisa los cambios a la pantalla solo.
     * forzar = true salta la espera de un minuto entre descargas (por ejemplo, un botón "reintentar").
     */
    fun refrescar(forzar: Boolean = false) {
        viewModelScope.launch {
            avisoSinConexion = repository.refrescar(forzar).isFailure
            // CU-07: al sincronizar también se revisan novedades (eventos y aperturas) de los favoritos
            eventoRepository.refrescar()
            repository.refrescarAperturasDeFavoritos()
        }
    }

    val recintos: StateFlow<List<Recinto>> =
        repository.listar().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Recinto tocado en el mapa; se muestra en la tarjeta inferior
    var idSeleccionado by mutableStateOf<Int?>(null)
        private set

    /**
     * Marca un recinto como seleccionado al tocar su marcador.
     */
    fun seleccionar(id: Int) {
        idSeleccionado = id
    }
}
