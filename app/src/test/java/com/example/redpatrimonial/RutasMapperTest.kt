package com.example.redpatrimonial

import com.example.redpatrimonial.model.EstadoSolicitud
import com.example.redpatrimonial.model.TipoRuta
import com.example.redpatrimonial.network.dto.DisponibilidadApiDto
import com.example.redpatrimonial.network.dto.RutaApiDto
import com.example.redpatrimonial.network.dto.SalidaApiDto
import com.example.redpatrimonial.network.dto.SolicitudResumenApiDto
import com.example.redpatrimonial.network.dto.aEntidad
import com.example.redpatrimonial.network.dto.aEntidades
import com.example.redpatrimonial.network.dto.diaDesdeApi
import com.example.redpatrimonial.network.dto.diaHaciaApi
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Conversión del JSON de ms-rutas (con la forma que entrega el backend) a las entidades de Room.
 */
class RutasMapperTest {

    private val gson = Gson()

    @Test
    fun convierteLaRutaConSusParadasEnOrden() {
        val json = """
            {"id":2,"idUsuario":null,"nombre":"Tesoros Coloniales del Centro","descripcion":"Templos antiguos.",
             "tipo":"OFICIAL","duracionTotalMin":104,"distanciaKm":1.7,"fechaCreacion":"2026-11-29T10:00:00",
             "paradas":[{"id":7,"idRecinto":10,"orden":2,"trasladoDesdeAnteriorMin":2,"tiempoVisitaMin":20},
                        {"id":6,"idRecinto":1,"orden":1,"trasladoDesdeAnteriorMin":0,"tiempoVisitaMin":20},
                        {"id":8,"idRecinto":2,"orden":3,"trasladoDesdeAnteriorMin":15,"tiempoVisitaMin":25}]}
        """.trimIndent()

        val (ruta, paradas) = gson.fromJson(json, RutaApiDto::class.java).aEntidades()

        assertEquals(2, ruta.id)
        assertEquals(TipoRuta.OFICIAL, ruta.tipo)
        assertEquals(104, ruta.duracionMin)
        assertEquals(1.7, ruta.distanciaKm, 0.0)
        assertNull(ruta.idUsuario)
        assertEquals(listOf(1, 10, 2), paradas.map { it.idRecinto })
        assertEquals(listOf(1, 2, 3), paradas.map { it.orden })
        assertEquals(25, paradas.last().tiempoVisitaMin)
        assertEquals(setOf(2), paradas.map { it.idRuta }.toSet())
    }

    @Test
    fun convierteLaSalidaConSuRuta() {
        val json = """
            {"id":3,"idDocente":1,"ruta":{"id":2,"nombre":"Tesoros"},"fecha":"2026-12-09",
             "horaInicio":"10:00:00","tamanoGrupo":32,"nivelEducativo":"2° medio","observaciones":null}
        """.trimIndent()

        val salida = gson.fromJson(json, SalidaApiDto::class.java).aEntidad()

        assertEquals(2, salida.idRuta)
        assertEquals("10:00", salida.hora)
        assertEquals("", salida.observaciones)
    }

    @Test
    fun convierteElResumenDeSolicitud() {
        val json = """
            {"id":5,"idSalida":3,"idDocente":1,"idRecinto":4,"idRuta":1,"fecha":"2026-11-16",
             "horaInicio":"09:30:00","tamanoGrupo":28,"comentario":null,"estado":"ACEPTADA","idGuia":4,
             "fechaSolicitud":"2026-11-01T12:00:00"}
        """.trimIndent()

        val solicitud = gson.fromJson(json, SolicitudResumenApiDto::class.java).aEntidad()

        assertEquals(EstadoSolicitud.ACEPTADA, solicitud.estado)
        assertEquals(4, solicitud.idGuia)
        assertEquals("09:30", solicitud.hora)
        assertEquals(3, solicitud.idSalida)
    }

    @Test
    fun losDiasSeConviertenEnAmbosSentidos() {
        assertEquals("Lunes", diaDesdeApi(1))
        assertEquals("Domingo", diaDesdeApi(7))
        assertEquals(3, diaHaciaApi("Miércoles"))
        (1..7).forEach { assertEquals(it, diaHaciaApi(diaDesdeApi(it))) }

        val bloque = DisponibilidadApiDto(id = 9, diaSemana = 6, horaInicio = "10:00:00", horaFin = "14:00:00").aEntidad(idGuia = 5)
        assertEquals("Sábado", bloque.diaSemana)
        assertEquals("14:00", bloque.horaFin)
        assertEquals(5, bloque.idGuia)
    }
}
