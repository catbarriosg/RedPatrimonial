package com.example.redpatrimonial.repository

import android.content.Context
import com.example.redpatrimonial.dao.EventoDao
import com.example.redpatrimonial.database.DatabaseProvider
import com.example.redpatrimonial.model.Evento
import com.example.redpatrimonial.model.EventoConRecinto
import com.example.redpatrimonial.network.ApiClient
import com.example.redpatrimonial.network.api.RecintosApi
import com.example.redpatrimonial.network.dto.aEntidad
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Repositorio de eventos. Room es la caché que leen las pantallas;
 * refrescar() la reemplaza con los eventos de ms-recintos.
 */
class EventoRepository(
    private val eventoDao: EventoDao,
    private val api: RecintosApi
) {
    /**
     * Eventos visibles para el público.
     */
    fun listarVisibles(): Flow<List<EventoConRecinto>> {
        return eventoDao.eventoListarVisibles()
    }

    /**
     * Descarga los eventos de ms-recintos y reemplaza la caché.
     * - incluirOcultos = true (moderación del admin) usa /api/eventos/todos, que exige token.
     * - Si falla la red, devuelve Result.failure y se siguen mostrando los eventos guardados.
     * Los eventos se muestran unidos a su recinto (INNER JOIN), así que conviene refrescar antes los recintos.
     */
    suspend fun refrescar(incluirOcultos: Boolean = false, forzar: Boolean = false): Result<Unit> = mutex.withLock {
        if (!forzar && incluirOcultos == ultimoConOcultos &&
            System.currentTimeMillis() - ultimoRefresco < INTERVALO_MINIMO_MS
        ) {
            return Result.success(Unit)
        }
        runCatching {
            val remotos = if (incluirOcultos) api.listarTodosLosEventos() else api.listarEventos()
            eventoDao.eventoReemplazarTodos(remotos.filter { it.id != null && it.recinto?.id != null }.map { it.aEntidad() })
            ultimoRefresco = System.currentTimeMillis()
            ultimoConOcultos = incluirOcultos
        }
    }

    /**
     * Todos los eventos, incluidos los ocultos (moderación).
     */
    fun listarTodos(): Flow<List<EventoConRecinto>> {
        return eventoDao.eventoListarTodos()
    }

    /**
     * Un evento con los datos de su recinto.
     */
    fun obtener(id: Int): Flow<EventoConRecinto?> {
        return eventoDao.eventoObtener(id)
    }

    /**
     * Eventos visibles de un recinto.
     */
    fun listarPorRecinto(idRecinto: Int): Flow<List<Evento>> {
        return eventoDao.eventoListarPorRecinto(idRecinto)
    }

    /**
     * Guarda un evento nuevo (CU-19).
     */
    suspend fun publicar(evento: Evento) {
        eventoDao.eventoAlmacenar(evento)
    }

    /**
     * Muestra u oculta un evento (CU-25).
     */
    suspend fun cambiarVisibilidad(id: Int, visible: Boolean) {
        eventoDao.eventoCambiarVisibilidad(id, visible)
    }

    companion object {
        private const val INTERVALO_MINIMO_MS = 60_000L

        private val mutex = Mutex()

        @Volatile
        private var ultimoRefresco = 0L

        @Volatile
        private var ultimoConOcultos = false

        /** Arma el repositorio con el DAO de Room y la API de ms-recintos. */
        fun crear(context: Context): EventoRepository = EventoRepository(
            DatabaseProvider.obtenerBaseDatos(context).eventoDao(),
            ApiClient.obtener(context).recintos.create(RecintosApi::class.java)
        )
    }
}
