package com.example.redpatrimonial.network.dto

/**
 * Formas del JSON de ms-rutas. Se convierten a las entidades de Room con RutasMapper.kt.
 */

data class ParadaApiDto(
    val idRecinto: Long?,
    val orden: Int?,
    val trasladoDesdeAnteriorMin: Int?,
    val tiempoVisitaMin: Int?
)

data class RutaApiDto(
    val id: Long?,
    val idUsuario: Long?,
    val nombre: String?,
    val descripcion: String?,
    val tipo: String?,
    val duracionTotalMin: Int?,
    val distanciaKm: Double?,
    val fechaCreacion: String?,
    val paradas: List<ParadaApiDto>?
)

// Solo se necesita el id de la ruta anidada en una salida
data class ReferenciaApiDto(val id: Long?)

data class SalidaApiDto(
    val id: Long?,
    val idDocente: Long?,
    val ruta: ReferenciaApiDto?,
    val fecha: String?,
    val horaInicio: String?,
    val tamanoGrupo: Int?,
    val nivelEducativo: String?,
    val observaciones: String?
)

// GET /api/solicitudes/resumen. estado: PENDIENTE, ASIGNADA, ACEPTADA o RECHAZADA
data class SolicitudResumenApiDto(
    val id: Long?,
    val idSalida: Long?,
    val idDocente: Long?,
    val idRecinto: Long?,
    val idRuta: Long?,
    val fecha: String?,
    val horaInicio: String?,
    val tamanoGrupo: Int?,
    val comentario: String?,
    val estado: String?,
    val idGuia: Long?,
    val fechaSolicitud: String?
)

// GET /api/guias/{idGuia}/asignaciones: solo se usa para encontrar el id de la asignación de una solicitud
data class AsignacionApiDto(
    val id: Long?,
    val solicitud: ReferenciaApiDto?,
    val respuesta: String?
)

// diaSemana: 1 = lunes ... 7 = domingo. Horas "HH:MM" (al enviar) o "HH:MM:SS" (al recibir)
data class DisponibilidadApiDto(
    val id: Long?,
    val diaSemana: Int?,
    val horaInicio: String?,
    val horaFin: String?
)

// ---- Cuerpos de las escrituras ----

data class ParadaEscrituraDto(
    val idRecinto: Long,
    val tiempoVisitaMin: Int
)

// La distancia y los traslados los calcula ms-rutas con las coordenadas de ms-recintos
data class RutaEscrituraDto(
    val idUsuario: Long?,
    val nombre: String,
    val descripcion: String,
    val tipo: String,
    val paradas: List<ParadaEscrituraDto>
)

data class SalidaEscrituraDto(
    val idDocente: Long,
    val idRuta: Long,
    val fecha: String,
    val horaInicio: String,
    val tamanoGrupo: Int,
    val nivelEducativo: String,
    val observaciones: String,
    val solicitarGuia: Boolean,
    val idRecintoGuia: Long?,
    val comentario: String
)

data class AsignacionEscrituraDto(
    val idSolicitud: Long,
    val idGuia: Long,
    val idEncargado: Long
)

data class RespuestaAsignacionDto(
    val acepta: Boolean,
    val motivoRechazo: String?
)
