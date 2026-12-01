package com.example.redpatrimonial.network.api

import com.example.redpatrimonial.network.dto.AsignacionApiDto
import com.example.redpatrimonial.network.dto.AsignacionEscrituraDto
import com.example.redpatrimonial.network.dto.DisponibilidadApiDto
import com.example.redpatrimonial.network.dto.RespuestaAsignacionDto
import com.example.redpatrimonial.network.dto.RutaApiDto
import com.example.redpatrimonial.network.dto.RutaEscrituraDto
import com.example.redpatrimonial.network.dto.SalidaApiDto
import com.example.redpatrimonial.network.dto.SalidaEscrituraDto
import com.example.redpatrimonial.network.dto.SolicitudResumenApiDto
import com.google.gson.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Endpoints de ms-rutas (puerto 8083) que usa la app.
 * Solo el listado y detalle de rutas son públicos; el resto lleva token (lo agrega AuthInterceptor).
 * Las respuestas que la app no necesita leer se reciben como JsonObject.
 */
interface RutasApi {

    // ---- Rutas ----

    // Sin parámetros: rutas oficiales (público). Con idUsuario: rutas personalizadas de ese usuario
    @GET("api/rutas")
    suspend fun listarRutas(@Query("idUsuario") idUsuario: Long? = null): List<RutaApiDto>

    // ms-rutas calcula distancia y traslados consultando a ms-recintos
    @POST("api/rutas")
    suspend fun crearRuta(@Body ruta: RutaEscrituraDto): RutaApiDto

    @DELETE("api/rutas/{id}")
    suspend fun eliminarRuta(@Path("id") idRuta: Long): JsonObject

    // ---- Salidas pedagógicas (docente) ----

    @GET("api/salidas")
    suspend fun listarSalidas(@Query("idDocente") idDocente: Long): List<SalidaApiDto>

    // Si solicitarGuia es true, el backend crea también la solicitud de guía
    @POST("api/salidas")
    suspend fun planificarSalida(@Body salida: SalidaEscrituraDto): SalidaApiDto

    // ---- Solicitudes y asignaciones de guías ----

    // Estado combinado de la solicitud y su asignación; se filtra por docente, recinto o guía
    @GET("api/solicitudes/resumen")
    suspend fun resumenSolicitudes(
        @Query("idDocente") idDocente: Long? = null,
        @Query("idRecinto") idRecinto: Long? = null,
        @Query("idGuia") idGuia: Long? = null
    ): List<SolicitudResumenApiDto>

    @PATCH("api/solicitudes/{id}/rechazo")
    suspend fun rechazarSolicitud(@Path("id") idSolicitud: Long): JsonObject

    @POST("api/asignaciones")
    suspend fun asignarGuia(@Body asignacion: AsignacionEscrituraDto): JsonObject

    @GET("api/guias/{idGuia}/asignaciones")
    suspend fun asignacionesGuia(@Path("idGuia") idGuia: Long): List<AsignacionApiDto>

    @PATCH("api/asignaciones/{id}/respuesta")
    suspend fun responderAsignacion(@Path("id") idAsignacion: Long, @Body respuesta: RespuestaAsignacionDto): JsonObject

    // ---- Disponibilidad del guía ----

    @GET("api/guias/{idGuia}/disponibilidad")
    suspend fun listarDisponibilidad(@Path("idGuia") idGuia: Long): List<DisponibilidadApiDto>

    @POST("api/guias/{idGuia}/disponibilidad")
    suspend fun agregarDisponibilidad(@Path("idGuia") idGuia: Long, @Body bloque: DisponibilidadApiDto): DisponibilidadApiDto

    @DELETE("api/disponibilidad/{id}")
    suspend fun eliminarDisponibilidad(@Path("id") idBloque: Long): JsonObject
}
