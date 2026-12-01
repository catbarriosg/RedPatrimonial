package com.example.redpatrimonial

import com.example.redpatrimonial.model.Rol
import com.example.redpatrimonial.network.SesionGuardada
import com.example.redpatrimonial.network.dto.HorarioApiDto
import com.example.redpatrimonial.network.dto.SesionApiDto
import com.example.redpatrimonial.network.dto.aSesionGuardada
import com.example.redpatrimonial.network.dto.aUsuario
import com.example.redpatrimonial.network.dto.esHorarioValido
import com.example.redpatrimonial.network.dto.horariosHaciaApi
import com.example.redpatrimonial.network.mensajeHttp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de la Etapa 5: sesión del login, horarios que se envían al backend y mensajes de error.
 */
class SesionYEscriturasTest {

    @Test
    fun laRespuestaDelLoginSeConvierteEnSesionYUsuario() {
        val respuesta = SesionApiDto(id = 2, nombre = "Encargado", email = "encargado@demo.cl", rol = "ENCARGADO", token = "jwt")

        val sesion = respuesta.aSesionGuardada()
        val usuario = sesion.aUsuario()!!

        assertEquals("jwt", sesion.token)
        assertEquals(2, usuario.id)
        assertEquals(Rol.ENCARGADO, usuario.rol)
        // La contraseña nunca se guarda en el teléfono
        assertEquals("", usuario.pass)
    }

    @Test
    fun unRolDesconocidoNoRestauraLaSesion() {
        assertNull(SesionGuardada(1, "X", "x@demo.cl", "SUPERUSUARIO", "", "jwt").aUsuario())
    }

    @Test
    fun validaLosTextosDeHorario() {
        assertTrue(esHorarioValido("09:00 - 18:00"))
        assertTrue(esHorarioValido("09:30-13:00"))
        assertTrue(esHorarioValido("Cerrado"))
        assertTrue(esHorarioValido(" cerrado "))
        assertTrue(esHorarioValido("Cerrado por restauración"))
        assertFalse(esHorarioValido("18:00 - 09:00"))
        assertFalse(esHorarioValido("9 a 18"))
        assertFalse(esHorarioValido("Por definir"))
        assertFalse(esHorarioValido("25:00 - 26:00"))
    }

    @Test
    fun losHorariosDeLaFichaSeExpandenPorDia() {
        val horarios = horariosHaciaApi("09:00 - 18:00", "10:00 - 13:00", "Cerrado")

        // Lunes a viernes + sábado; el domingo cerrado no genera entrada
        assertEquals((1..6).toList(), horarios.map { it.diaSemana })
        assertEquals(HorarioApiDto(1, "09:00", "18:00"), horarios.first())
        assertEquals(HorarioApiDto(6, "10:00", "13:00"), horarios.last())
    }

    @Test
    fun elMensajeDeErrorVieneDelBackend() {
        val cuerpo = """{"timestamp":"2026-11-29T10:00:00","estado":"SIN_PERMISO","mensaje":"Su rol no tiene permiso para esta acción"}"""
        assertEquals("Su rol no tiene permiso para esta acción", mensajeHttp(403, cuerpo))
    }

    @Test
    fun losErroresDeValidacionIncluyenLosDetalles() {
        val cuerpo = """{"estado":"VALIDACION_FALLIDA","mensaje":"Los datos enviados no cumplen con los requisitos",
            "detalles":{"direccion":"La dirección es obligatoria"}}"""
        assertEquals(
            "Los datos enviados no cumplen con los requisitos: La dirección es obligatoria",
            mensajeHttp(400, cuerpo)
        )
    }

    @Test
    fun sinCuerpoSeUsaUnMensajeSegunElCodigo() {
        assertEquals("Tu rol no tiene permiso para esta acción.", mensajeHttp(403, null))
        assertEquals("El servidor respondió con un error (500).", mensajeHttp(500, "<html>error</html>"))
    }
}
