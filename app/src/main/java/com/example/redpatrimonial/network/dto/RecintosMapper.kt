package com.example.redpatrimonial.network.dto

import com.example.redpatrimonial.model.AperturaEspecial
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

/** Apertura especial del backend -> entidad Room. Horas "10:00:00" -> "10:00". */
fun AperturaLecturaDto.aEntidad(idRecintoPorDefecto: Int): AperturaEspecial = AperturaEspecial(
    id = requireNotNull(id) { "Apertura sin id" }.toInt(),
    idRecinto = idRecinto?.toInt() ?: idRecintoPorDefecto,
    fecha = fecha.orEmpty(),
    horaInicio = hora(horaInicio),
    horaFin = hora(horaFin),
    motivo = motivo.orEmpty()
)

private fun aMilisegundos(fecha: String): Long? = runCatching {
    LocalDateTime.parse(fecha).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
}.getOrNull()

// "09:00 - 18:00" (también acepta sin espacios alrededor del guion)
private val FORMATO_HORARIO = Regex("""^([01]\d|2[0-3]):([0-5]\d)\s*-\s*([01]\d|2[0-3]):([0-5]\d)$""")

/** Un texto de horario es válido si empieza con "Cerrado" o es "HH:MM - HH:MM" con la apertura antes del cierre. */
fun esHorarioValido(texto: String): Boolean {
    val limpio = texto.trim()
    // "Cerrado" o un texto que empiece así ("Cerrado por restauración") significa sin atención ese día
    if (limpio.startsWith(SIN_HORARIO, ignoreCase = true)) return true
    val partes = FORMATO_HORARIO.matchEntire(limpio)?.groupValues ?: return false
    val inicio = partes[1].toInt() * 60 + partes[2].toInt()
    val fin = partes[3].toInt() * 60 + partes[4].toInt()
    return inicio < fin
}

/**
 * Textos de la ficha -> horario semanal para PUT /api/recintos/{id}/horarios.
 * El horario de semana se aplica de lunes a viernes (días 1 a 5); "Cerrado" no genera entrada.
 * Se asume que los textos ya pasaron por esHorarioValido.
 */
fun horariosHaciaApi(semana: String, sabado: String, domingo: String): List<HorarioApiDto> {
    fun entradas(texto: String, dias: IntRange): List<HorarioApiDto> {
        val partes = FORMATO_HORARIO.matchEntire(texto.trim())?.groupValues ?: return emptyList()
        return dias.map { HorarioApiDto(it, "${partes[1]}:${partes[2]}", "${partes[3]}:${partes[4]}") }
    }
    return entradas(semana, 1..5) + entradas(sabado, 6..6) + entradas(domingo, 7..7)
}
