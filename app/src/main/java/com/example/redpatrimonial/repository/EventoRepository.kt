package com.example.redpatrimonial.repository

import android.content.Context
import com.example.redpatrimonial.dao.EventoDao
import com.example.redpatrimonial.database.DatabaseProvider
import com.example.redpatrimonial.model.Evento
import com.example.redpatrimonial.model.EventoConRecinto
import com.example.redpatrimonial.network.ApiClient
import com.example.redpatrimonial.network.ErrorApp
import com.example.redpatrimonial.network.TokenStore
import com.example.redpatrimonial.network.api.RecintosApi
import com.example.redpatrimonial.network.dto.EventoEscrituraDto
import com.example.redpatrimonial.network.dto.ModeracionApiDto
import com.example.redpatrimonial.network.dto.aEntidad
import com.example.redpatrimonial.network.dto.tipoEventoHaciaApi
import com.example.redpatrimonial.util.AvisosNovedades
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Repositorio de eventos. Room es la caché que leen las pantallas;
 * refrescar() la reemplaza con los eventos de ms-recintos.
 */
class EventoRepository(
    private val eventoDao: EventoDao,
    private val api: RecintosApi,
    // Id del usuario con sesión (con token) o null
    private val idUsuarioActual: () -> Int?,
    // CU-07: recibe los eventos nuevos encontrados al sincronizar (AvisosNovedades decide si notificar)
    private val avisarNuevos: suspend (List<Evento>) -> Unit = {}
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
            val eventos = remotos.filter { it.id != null && it.recinto?.id != null }.map { it.aEntidad() }
            // CU-07: los eventos que no estaban en la caché son novedades
            val conocidos = eventoDao.eventoIds().toSet()
            eventoDao.eventoReemplazarTodos(eventos)
            ultimoRefresco = System.currentTimeMillis()
            ultimoConOcultos = incluirOcultos
            val nuevos = eventos.filter { it.id !in conocidos }
            if (conocidos.isNotEmpty() && nuevos.isNotEmpty()) {
                runCatching { avisarNuevos(nuevos) }
            }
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

    // ---- Escrituras: primero ms-recintos (con token), luego Room. Si falla, Result.failure y Room queda igual ----

    private fun idConSesion(): Long =
        idUsuarioActual()?.toLong() ?: throw ErrorApp("Para guardar cambios inicia sesión con conexión al servidor.")

    /**
     * Publica un evento nuevo (CU-19). Room lo guarda con el id que asignó el servidor.
     * Fecha "AAAA-MM-DD" y hora "HH:MM" se unen en fechaInicio "AAAA-MM-DDTHH:MM:00".
     */
    suspend fun publicar(evento: Evento): Result<Unit> = runCatching {
        // El autor es siempre el usuario con sesión (el que tiene el token)
        val idAutor = idConSesion()
        val creado = api.publicarEvento(
            EventoEscrituraDto(
                idRecinto = evento.idRecinto.toLong(),
                idAutor = idAutor,
                titulo = evento.titulo,
                descripcion = evento.descripcion,
                tipo = tipoEventoHaciaApi(evento.tipo),
                fechaInicio = "${evento.fecha}T${evento.hora}:00"
            )
        )
        eventoDao.eventoAlmacenar(creado.aEntidad())
    }

    /**
     * Muestra u oculta un evento (CU-25, moderación del ADMIN).
     */
    suspend fun cambiarVisibilidad(id: Int, visible: Boolean): Result<Unit> = runCatching {
        val idAdmin = idConSesion()
        api.moderarEvento(id.toLong(), ModeracionApiDto(if (visible) "APROBAR" else "OCULTAR", idAdmin, motivo = null))
        eventoDao.eventoCambiarVisibilidad(id, visible)
    }

    companion object {
        private const val INTERVALO_MINIMO_MS = 60_000L

        private val mutex = Mutex()

        @Volatile
        private var ultimoRefresco = 0L

        @Volatile
        private var ultimoConOcultos = false

        /** Arma el repositorio con el DAO de Room, la API de ms-recintos y la sesión actual. */
        fun crear(context: Context): EventoRepository = EventoRepository(
            DatabaseProvider.obtenerBaseDatos(context).eventoDao(),
            ApiClient.obtener(context).recintos.create(RecintosApi::class.java),
            TokenStore.obtener(context)::idUsuario,
            AvisosNovedades(context)::eventosNuevos
        )
    }
}
