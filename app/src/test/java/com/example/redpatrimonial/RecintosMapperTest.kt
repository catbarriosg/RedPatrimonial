package com.example.redpatrimonial

import com.example.redpatrimonial.model.EstadoApertura
import com.example.redpatrimonial.network.dto.EventoApiDto
import com.example.redpatrimonial.network.dto.HorarioApiDto
import com.example.redpatrimonial.network.dto.RecintoApiDto
import com.example.redpatrimonial.network.dto.SIN_HORARIO
import com.example.redpatrimonial.network.dto.aEntidad
import com.example.redpatrimonial.network.dto.resumirHorarios
import com.example.redpatrimonial.network.dto.tipoEventoDesdeApi
import com.example.redpatrimonial.network.dto.tipoEventoHaciaApi
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Prueba la conversión del JSON de ms-recintos (tal como lo entrega el backend) a las entidades de Room.
 */
class RecintosMapperTest {

    private val gson = Gson()

    // JSON con la forma real de GET /api/recintos/{id} (comuna y tipo anidados, id Long, enum como texto)
    private val jsonRecinto = """
        {"id":1,"nombreOficial":"Iglesia de San Francisco",
         "comuna":{"id":1,"nombre":"Santiago"},"tipo":{"id":2,"nombre":"Iglesia"},
         "idEncargado":2,"idAdminRegistro":null,"direccion":"Av. Libertador Bernardo O'Higgins 834",
         "latitud":-33.444,"longitud":-70.6476,"resenaHistorica":"Inaugurada en 1618.",
         "categoria":"Monumento Nacional","estilo":"Colonial","siglo":"XVI",
         "estadoActual":"EN_CELEBRACION","fechaEstado":"2026-11-29T10:00:00","activo":true}
    """.trimIndent()

    private val horarios = listOf(
        HorarioApiDto(1, "09:00:00", "18:00:00"),
        HorarioApiDto(2, "09:00:00", "18:00:00"),
        HorarioApiDto(6, "10:00:00", "13:00:00")
    )

    @Test
    fun convierteElRecintoDelBackend() {
        val recinto = gson.fromJson(jsonRecinto, RecintoApiDto::class.java).aEntidad(horarios, anterior = null)

        assertEquals(1, recinto.id)
        assertEquals("Iglesia de San Francisco", recinto.nombre)
        assertEquals("Santiago", recinto.comuna)
        assertEquals("Iglesia", recinto.tipo)
        assertEquals(2, recinto.idEncargado)
        assertEquals(EstadoApertura.EN_CELEBRACION, recinto.estadoActual)
        assertEquals(-33.444, recinto.latitud, 0.0)
        assertEquals("09:00 - 18:00", recinto.horarioSemana)
        assertEquals("10:00 - 13:00", recinto.horarioSabado)
        assertEquals(SIN_HORARIO, recinto.horarioDomingo)
    }

    @Test
    fun sinHorariosDescargadosConservaLosDeLaCache() {
        val dto = gson.fromJson(jsonRecinto, RecintoApiDto::class.java)
        val anterior = dto.aEntidad(horarios, anterior = null)

        val recinto = dto.aEntidad(horarios = null, anterior = anterior)

        assertEquals("09:00 - 18:00", recinto.horarioSemana)
        assertEquals("10:00 - 13:00", recinto.horarioSabado)
    }

    @Test
    fun resumeHorariosVacios() {
        assertEquals(Triple(SIN_HORARIO, SIN_HORARIO, SIN_HORARIO), resumirHorarios(emptyList()))
    }

    @Test
    fun convierteElEventoSeparandoFechaYHora() {
        val json = """
            {"id":7,"recinto":$jsonRecinto,"idAutor":2,"titulo":"Misa Coral",
             "descripcion":"Actividad.","tipo":"LITURGICO","fechaInicio":"2026-11-22T11:00:00",
             "fechaFin":"2026-11-22T13:00:00","latitud":-33.444,"longitud":-70.6476,
             "visibilidad":"OCULTO","fechaPublicacion":"2026-11-01T09:30:15.123456"}
        """.trimIndent()

        val evento = gson.fromJson(json, EventoApiDto::class.java).aEntidad()

        assertEquals(7, evento.id)
        assertEquals(1, evento.idRecinto)
        assertEquals("Liturgia", evento.tipo)
        assertEquals("2026-11-22", evento.fecha)
        assertEquals("11:00", evento.hora)
        assertFalse(evento.visible)
        assertEquals(2, evento.idAutor)
        assertTrue(evento.fechaPublicacion > 0)
    }

    @Test
    fun losTiposDeEventoSeTraducenEnAmbosSentidos() {
        listOf("LITURGICO", "CONCIERTO", "EXPOSICION", "TOUR_CULTURAL", "AVISO").forEach { tipo ->
            assertEquals(tipo, tipoEventoHaciaApi(tipoEventoDesdeApi(tipo)))
        }
        assertEquals("Tour cultural", tipoEventoDesdeApi("TOUR_CULTURAL"))
    }
}
