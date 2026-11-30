package com.example.redpatrimonial.repository

import android.content.Context
import com.example.redpatrimonial.dao.VisitaDao
import com.example.redpatrimonial.database.DatabaseProvider
import com.example.redpatrimonial.model.DisponibilidadGuia
import com.example.redpatrimonial.model.EstadoSolicitud
import com.example.redpatrimonial.model.SalidaPedagogica
import com.example.redpatrimonial.model.SolicitudGuia
import com.example.redpatrimonial.model.VisitaQr
import com.example.redpatrimonial.network.ApiClient
import com.example.redpatrimonial.network.ErrorApp
import com.example.redpatrimonial.network.TokenStore
import com.example.redpatrimonial.network.api.RutasApi
import com.example.redpatrimonial.network.dto.AsignacionEscrituraDto
import com.example.redpatrimonial.network.dto.DisponibilidadApiDto
import com.example.redpatrimonial.network.dto.RespuestaAsignacionDto
import com.example.redpatrimonial.network.dto.SalidaEscrituraDto
import com.example.redpatrimonial.network.dto.aEntidad
import com.example.redpatrimonial.network.dto.diaHaciaApi
import kotlinx.coroutines.flow.Flow

/**
 * Repositorio de salidas, solicitudes de guía, disponibilidad y visitas por QR.
 * - Salidas, solicitudes, asignaciones y disponibilidad viven en ms-rutas: las escrituras van primero
 *   al servidor y, si las acepta, se copian a Room. Las reglas (quién puede asignar, disponibilidad
 *   del guía, etc.) las valida el backend y su mensaje llega a la pantalla.
 * - refrescarDocente/Recinto/Guia() actualizan la parte de la caché que muestra cada panel.
 * - Las visitas por QR quedan solo en el teléfono: el backend no tiene ese recurso.
 */
class VisitaRepository(
    private val visitaDao: VisitaDao,
    private val api: RutasApi,
    // Id del usuario con sesión (con token) o null
    private val idUsuarioActual: () -> Int?
) {
    private fun idConSesion(): Long =
        idUsuarioActual()?.toLong() ?: throw ErrorApp("Para guardar cambios inicia sesión con conexión al servidor.")

    // ---- Sincronización con ms-rutas ----

    /** Salidas y solicitudes de un docente (CU-12 a CU-14). */
    suspend fun refrescarDocente(idDocente: Int): Result<Unit> = runCatching {
        val salidas = api.listarSalidas(idDocente.toLong()).filter { it.id != null }.map { it.aEntidad() }
        visitaDao.salidaSincronizarDocente(idDocente, salidas)
        val solicitudes = api.resumenSolicitudes(idDocente = idDocente.toLong()).filter { it.id != null }.map { it.aEntidad() }
        visitaDao.solicitudSincronizarDocente(idDocente, solicitudes)
    }

    /** Solicitudes de guía de un recinto, para su encargado (CU-20). */
    suspend fun refrescarRecinto(idRecinto: Int): Result<Unit> = runCatching {
        val solicitudes = api.resumenSolicitudes(idRecinto = idRecinto.toLong()).filter { it.id != null }.map { it.aEntidad() }
        visitaDao.solicitudSincronizarRecinto(idRecinto, solicitudes)
    }

    /** Asignaciones, agenda y disponibilidad de un guía (CU-21 a CU-23). */
    suspend fun refrescarGuia(idGuia: Int): Result<Unit> = runCatching {
        val solicitudes = api.resumenSolicitudes(idGuia = idGuia.toLong()).filter { it.id != null }.map { it.aEntidad() }
        visitaDao.solicitudSincronizarGuia(idGuia, solicitudes)
        val bloques = api.listarDisponibilidad(idGuia.toLong()).filter { it.id != null }.map { it.aEntidad(idGuia) }
        visitaDao.disponibilidadSincronizar(idGuia, bloques)
    }

    // ---- Escrituras ----

    /**
     * CU-12 y CU-13: planifica la salida pedagógica en ms-rutas. Si el docente pidió guía,
     * el backend crea también la solicitud (y valida que el recinto sea parada de la ruta).
     * Las rutas locales de visitante (id negativo) no existen en el servidor.
     */
    suspend fun planificarSalida(
        salida: SalidaPedagogica,
        solicitarGuia: Boolean,
        idRecinto: Int,
        comentario: String
    ): Result<Unit> = runCatching {
        idConSesion()
        if (salida.idRuta <= 0) {
            throw ErrorApp("La ruta elegida solo está guardada en este teléfono. Elige una ruta oficial o una creada con sesión.")
        }
        val creada = api.planificarSalida(
            SalidaEscrituraDto(
                idDocente = salida.idDocente.toLong(),
                idRuta = salida.idRuta.toLong(),
                fecha = salida.fecha,
                horaInicio = salida.hora,
                tamanoGrupo = salida.tamanoGrupo,
                nivelEducativo = salida.nivelEducativo,
                observaciones = salida.observaciones,
                solicitarGuia = solicitarGuia,
                idRecintoGuia = if (solicitarGuia) idRecinto.toLong() else null,
                comentario = comentario
            )
        )
        visitaDao.salidaGuardarTodas(listOf(creada.aEntidad()))
        if (solicitarGuia) {
            // La solicitud la creó el servidor: se descarga para verla de inmediato
            refrescarDocente(salida.idDocente)
        }
    }

    /**
     * CU-20: el encargado asigna un guía. El backend revisa que la solicitud siga pendiente
     * y que el guía tenga disponibilidad ese día y hora.
     */
    suspend fun asignarGuia(idSolicitud: Int, idGuia: Int): Result<Unit> = runCatching {
        val idEncargado = idConSesion()
        api.asignarGuia(AsignacionEscrituraDto(idSolicitud.toLong(), idGuia.toLong(), idEncargado))
        visitaDao.solicitudActualizarEstado(idSolicitud, EstadoSolicitud.ASIGNADA, idGuia)
    }

    /**
     * CU-20: el encargado rechaza una solicitud pendiente.
     */
    suspend fun rechazarSolicitud(idSolicitud: Int): Result<Unit> = runCatching {
        idConSesion()
        api.rechazarSolicitud(idSolicitud.toLong())
        visitaDao.solicitudActualizarEstado(idSolicitud, EstadoSolicitud.RECHAZADA, null)
    }

    /**
     * CU-22: el guía acepta o rechaza el recorrido asignado.
     * El backend responde por id de asignación; se busca la asignación pendiente de esta solicitud.
     * Si rechaza, la solicitud vuelve a quedar pendiente para otro guía.
     */
    suspend fun responderAsignacion(solicitud: SolicitudGuia, acepta: Boolean): Result<Unit> = runCatching {
        val idUsuario = idConSesion()
        val idGuia = solicitud.idGuia?.toLong() ?: idUsuario
        val asignacion = api.asignacionesGuia(idGuia)
            .firstOrNull { it.solicitud?.id == solicitud.id.toLong() && it.respuesta == "PENDIENTE" }
            ?: throw ErrorApp("Esta asignación ya fue respondida o ya no está vigente.")
        api.responderAsignacion(
            requireNotNull(asignacion.id),
            RespuestaAsignacionDto(acepta, motivoRechazo = if (acepta) null else "Rechazado desde la app")
        )
        if (acepta) {
            visitaDao.solicitudActualizarEstado(solicitud.id, EstadoSolicitud.ACEPTADA, solicitud.idGuia)
        } else {
            visitaDao.solicitudActualizarEstado(solicitud.id, EstadoSolicitud.PENDIENTE, null)
        }
    }

    /**
     * CU-21: el guía agrega un bloque de disponibilidad. Room lo guarda con el id del servidor.
     */
    suspend fun agregarDisponibilidad(disponibilidad: DisponibilidadGuia): Result<Unit> = runCatching {
        idConSesion()
        val creado = api.agregarDisponibilidad(
            disponibilidad.idGuia.toLong(),
            DisponibilidadApiDto(
                id = null,
                diaSemana = diaHaciaApi(disponibilidad.diaSemana),
                horaInicio = disponibilidad.horaInicio,
                horaFin = disponibilidad.horaFin
            )
        )
        visitaDao.disponibilidadAlmacenar(creado.aEntidad(disponibilidad.idGuia))
    }

    /**
     * CU-21: el guía elimina un bloque de disponibilidad.
     */
    suspend fun eliminarDisponibilidad(id: Int): Result<Unit> = runCatching {
        idConSesion()
        api.eliminarDisponibilidad(id.toLong())
        visitaDao.disponibilidadEliminar(id)
    }

    // ---- Lecturas de la caché ----

    fun listarSalidas(idDocente: Int): Flow<List<SalidaPedagogica>> {
        return visitaDao.salidaListarPorDocente(idDocente)
    }

    fun listarSolicitudesDocente(idDocente: Int): Flow<List<SolicitudGuia>> {
        return visitaDao.solicitudListarPorDocente(idDocente)
    }

    fun listarSolicitudesRecinto(idRecinto: Int): Flow<List<SolicitudGuia>> {
        return visitaDao.solicitudListarPorRecinto(idRecinto)
    }

    /** Recorridos asignados al guía que aún no responde. */
    fun listarAsignacionesGuia(idGuia: Int): Flow<List<SolicitudGuia>> {
        return visitaDao.solicitudListarPorGuia(idGuia, EstadoSolicitud.ASIGNADA)
    }

    /** Recorridos que el guía aceptó (su agenda). */
    fun listarAgendaGuia(idGuia: Int): Flow<List<SolicitudGuia>> {
        return visitaDao.solicitudListarPorGuia(idGuia, EstadoSolicitud.ACEPTADA)
    }

    fun listarDisponibilidad(idGuia: Int): Flow<List<DisponibilidadGuia>> {
        return visitaDao.disponibilidadListar(idGuia)
    }

    // ---- Visitas por QR (solo locales) ----

    /**
     * CU-11: registra que se visitó un recinto escaneando su QR. Funciona sin conexión.
     */
    suspend fun registrarVisitaQr(idRecinto: Int) {
        visitaDao.visitaAlmacenar(VisitaQr(idRecinto = idRecinto))
    }

    fun listarVisitasQr(): Flow<List<VisitaQr>> {
        return visitaDao.visitaListar()
    }

    companion object {
        /** Arma el repositorio con el DAO de Room, la API de ms-rutas y la sesión actual. */
        fun crear(context: Context): VisitaRepository = VisitaRepository(
            DatabaseProvider.obtenerBaseDatos(context).visitaDao(),
            ApiClient.obtener(context).rutas.create(RutasApi::class.java),
            TokenStore.obtener(context)::idUsuario
        )
    }
}
