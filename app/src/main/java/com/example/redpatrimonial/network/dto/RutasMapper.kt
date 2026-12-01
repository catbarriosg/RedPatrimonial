package com.example.redpatrimonial.network.dto

import com.example.redpatrimonial.model.DisponibilidadGuia
import com.example.redpatrimonial.model.EstadoSolicitud
import com.example.redpatrimonial.model.ParadaRuta
import com.example.redpatrimonial.model.Ruta
import com.example.redpatrimonial.model.SalidaPedagogica
import com.example.redpatrimonial.model.SolicitudGuia
import com.example.redpatrimonial.model.TipoRuta
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Conversión entre los DTO de ms-rutas y las entidades de Room. Funciones puras, probadas con JUnit.
 */

// El backend usa 1 = lunes ... 7 = domingo; la app guarda el nombre del día
val DIAS_SEMANA = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")

fun diaDesdeApi(dia: Int?): String = DIAS_SEMANA.getOrNull((dia ?: 1) - 1) ?: DIAS_SEMANA.first()

fun diaHaciaApi(dia: String): Int = DIAS_SEMANA.indexOf(dia).let { if (it < 0) 1 else it + 1 }

/** "09:30:00" -> "09:30" */
private fun horaCorta(valor: String?): String = valor.orEmpty().take(5)

private fun milisegundos(fecha: String?): Long = fecha?.let {
    runCatching { LocalDateTime.parse(it).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }.getOrNull()
} ?: System.currentTimeMillis()

/**
 * Ruta del backend -> entidad Ruta + sus paradas. La duración total pasa a duracionMin;
 * el orden de cada parada es su posición en la lista (el backend ya las entrega ordenadas).
 */
fun RutaApiDto.aEntidades(): Pair<Ruta, List<ParadaRuta>> {
    val idRuta = requireNotNull(id) { "Ruta sin id" }.toInt()
    val ruta = Ruta(
        id = idRuta,
        nombre = nombre.orEmpty(),
        descripcion = descripcion.orEmpty(),
        tipo = if (tipo == TipoRuta.PERSONALIZADA.name) TipoRuta.PERSONALIZADA else TipoRuta.OFICIAL,
        distanciaKm = distanciaKm ?: 0.0,
        duracionMin = duracionTotalMin ?: 0,
        idUsuario = idUsuario?.toInt(),
        fechaCreacion = milisegundos(fechaCreacion)
    )
    val paradasRuta = paradas.orEmpty()
        .filter { it.idRecinto != null }
        .sortedBy { it.orden ?: Int.MAX_VALUE }
        .mapIndexed { indice, parada ->
            ParadaRuta(
                idRuta = idRuta,
                idRecinto = parada.idRecinto!!.toInt(),
                orden = indice + 1,
                tiempoVisitaMin = parada.tiempoVisitaMin ?: 20
            )
        }
    return Pair(ruta, paradasRuta)
}

fun SalidaApiDto.aEntidad(): SalidaPedagogica = SalidaPedagogica(
    id = requireNotNull(id) { "Salida sin id" }.toInt(),
    idDocente = idDocente?.toInt() ?: 0,
    idRuta = ruta?.id?.toInt() ?: 0,
    fecha = fecha.orEmpty(),
    hora = horaCorta(horaInicio),
    tamanoGrupo = tamanoGrupo ?: 0,
    nivelEducativo = nivelEducativo.orEmpty(),
    observaciones = observaciones.orEmpty()
)

fun SolicitudResumenApiDto.aEntidad(): SolicitudGuia = SolicitudGuia(
    id = requireNotNull(id) { "Solicitud sin id" }.toInt(),
    idSalida = idSalida?.toInt() ?: 0,
    idDocente = idDocente?.toInt() ?: 0,
    idRecinto = idRecinto?.toInt() ?: 0,
    fecha = fecha.orEmpty(),
    hora = horaCorta(horaInicio),
    tamanoGrupo = tamanoGrupo ?: 0,
    comentario = comentario.orEmpty(),
    estado = EstadoSolicitud.entries.firstOrNull { it.name == estado } ?: EstadoSolicitud.PENDIENTE,
    idGuia = idGuia?.toInt(),
    fechaSolicitud = milisegundos(fechaSolicitud)
)

fun DisponibilidadApiDto.aEntidad(idGuia: Int): DisponibilidadGuia = DisponibilidadGuia(
    id = requireNotNull(id) { "Bloque sin id" }.toInt(),
    idGuia = idGuia,
    diaSemana = diaDesdeApi(diaSemana),
    horaInicio = horaCorta(horaInicio),
    horaFin = horaCorta(horaFin)
)
