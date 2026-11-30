package com.example.redpatrimonial.network.dto

import com.example.redpatrimonial.model.EstadoApertura
import com.example.redpatrimonial.model.Evento
import com.example.redpatrimonial.model.Recinto
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Conversión de los DTO de ms-recintos a las entidades de Room.
 * Son funciones puras (sin Android) para poder probarlas con JUnit.
 */

const val SIN_HORARIO = "Cerrado"

// Los textos son los que la app ya usaba en filtros y tarjetas
private val TIPOS_EVENTO = mapOf(
    "LITURGICO" to "Liturgia",
    "CONCIERTO" to "Concierto",
    "EXPOSICION" to "Exposición",
    "TOUR_CULTURAL" to "Tour cultural",
    "AVISO" to "Aviso"
)

fun tipoEventoDesdeApi(tipo: String?): String = TIPOS_EVENTO[tipo] ?: tipo.orEmpty()

fun tipoEventoHaciaApi(tipo: String): String =
    TIPOS_EVENTO.entries.firstOrNull { it.value == tipo }?.key ?: "AVISO"

/** "09:00:00" -> "09:00" */
private fun hora(valor: String?): String = valor.orEmpty().take(5)

/**
 * Resume los horarios por día en los tres textos que muestra la ficha.
 * Lunes (día 1) representa la semana; sábado es el día 6 y domingo el 7. Sin horario: "Cerrado".
 */
fun resumirHorarios(horarios: List<HorarioApiDto>): Triple<String, String, String> {
    fun texto(dia: Int): String {
        val h = horarios.firstOrNull { it.diaSemana == dia } ?: return SIN_HORARIO
        if (h.horaApertura == null || h.horaCierre == null) return SIN_HORARIO
        return "${hora(h.horaApertura)} - ${hora(h.horaCierre)}"
    }
    return Triple(texto(1), texto(6), texto(7))
}

/**
 * Recinto del backend -> entidad Room. Los Long del backend pasan a Int.
 * horarios = null significa que no se pudieron descargar: se conservan los de la caché (anterior).
 */
fun RecintoApiDto.aEntidad(horarios: List<HorarioApiDto>?, anterior: Recinto?): Recinto {
    val (semana, sabado, domingo) = when {
        horarios != null -> resumirHorarios(horarios)
        anterior != null -> Triple(anterior.horarioSemana, anterior.horarioSabado, anterior.horarioDomingo)
        else -> Triple(SIN_HORARIO, SIN_HORARIO, SIN_HORARIO)
    }
    return Recinto(
        id = requireNotNull(id) { "Recinto sin id" }.toInt(),
        nombre = nombreOficial.orEmpty(),
        tipo = tipo?.nombre.orEmpty(),
        comuna = comuna?.nombre.orEmpty(),
        direccion = direccion.orEmpty(),
        latitud = latitud ?: 0.0,
        longitud = longitud ?: 0.0,
        categoria = categoria.orEmpty(),
        estilo = estilo.orEmpty(),
        siglo = siglo.orEmpty(),
        resenaHistorica = resenaHistorica.orEmpty(),
        horarioSemana = semana,
        horarioSabado = sabado,
        horarioDomingo = domingo,
        estadoActual = EstadoApertura.entries.firstOrNull { it.name == estadoActual } ?: EstadoApertura.ABIERTO,
        idEncargado = idEncargado?.toInt(),
        activo = activo ?: true
    )
}

/** Evento del backend -> entidad Room. fechaInicio "2026-11-22T11:00:00" se separa en fecha y hora. */
fun EventoApiDto.aEntidad(): Evento {
    val inicio = fechaInicio.orEmpty()
    return Evento(
        id = requireNotNull(id) { "Evento sin id" }.toInt(),
        idRecinto = requireNotNull(recinto?.id) { "Evento sin recinto" }.toInt(),
        titulo = titulo.orEmpty(),
        tipo = tipoEventoDesdeApi(tipo),
        descripcion = descripcion.orEmpty(),
        fecha = inicio.substringBefore('T'),
        hora = hora(inicio.substringAfter('T', "")),
        visible = visibilidad != "OCULTO",
        idAutor = idAutor?.toInt(),
        fechaPublicacion = fechaPublicacion?.let { aMilisegundos(it) } ?: System.currentTimeMillis()
    )
}

private fun aMilisegundos(fecha: String): Long? = runCatching {
    LocalDateTime.parse(fecha).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}.getOrNull()
