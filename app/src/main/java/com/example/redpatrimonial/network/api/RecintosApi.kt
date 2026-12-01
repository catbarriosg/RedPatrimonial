package com.example.redpatrimonial.network.api

import com.example.redpatrimonial.network.dto.AperturaApiDto
import com.example.redpatrimonial.network.dto.AperturaLecturaDto
import com.example.redpatrimonial.network.dto.MultimediaApiDto
import com.example.redpatrimonial.network.dto.CambioEstadoApiDto
import com.example.redpatrimonial.network.dto.CatalogoApiDto
import com.example.redpatrimonial.network.dto.EventoApiDto
import com.example.redpatrimonial.network.dto.EventoEscrituraDto
import com.example.redpatrimonial.network.dto.HorarioApiDto
import com.example.redpatrimonial.network.dto.ModeracionApiDto
import com.example.redpatrimonial.network.dto.NuevaComunaDto
import com.example.redpatrimonial.network.dto.RecintoApiDto
import com.example.redpatrimonial.network.dto.RecintoEscrituraDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

/**
 * Endpoints de ms-recintos (puerto 8081) que usa la app.
 * Retrofit genera la implementación: cada función hace la petición HTTP y convierte el JSON con Gson.
 * Las lecturas del catálogo son públicas; las escrituras llevan el token (lo agrega AuthInterceptor).
 */
interface RecintosApi {

    // ---- Lecturas públicas ----

    // Solo recintos activos, ordenados por nombre
    @GET("api/recintos")
    suspend fun listarRecintos(): List<RecintoApiDto>

    @GET("api/recintos/{id}/horarios")
    suspend fun listarHorarios(@Path("id") idRecinto: Long): List<HorarioApiDto>

    // Solo eventos visibles
    @GET("api/eventos")
    suspend fun listarEventos(): List<EventoApiDto>

    @GET("api/comunas")
    suspend fun listarComunas(): List<CatalogoApiDto>

    @GET("api/tipos-recinto")
    suspend fun listarTiposRecinto(): List<CatalogoApiDto>

    // Aperturas especiales de un recinto (CU-04)
    @GET("api/recintos/{id}/aperturas")
    suspend fun listarAperturas(@Path("id") idRecinto: Long): List<AperturaLecturaDto>

    // Galería multimedia de un recinto (CU-03)
    @GET("api/recintos/{id}/multimedia")
    suspend fun listarMultimedia(@Path("id") idRecinto: Long): List<MultimediaApiDto>

    // ---- Con token ----

    // Visibles y ocultos (moderación del admin)
    @GET("api/eventos/todos")
    suspend fun listarTodosLosEventos(): List<EventoApiDto>

    // Solo ADMIN
    @POST("api/comunas")
    suspend fun crearComuna(@Body comuna: NuevaComunaDto): CatalogoApiDto

    // Solo ADMIN (registrar nodo de la red)
    @POST("api/recintos")
    suspend fun registrarRecinto(@Body recinto: RecintoEscrituraDto): RecintoApiDto

    @PUT("api/recintos/{id}")
    suspend fun actualizarRecinto(@Path("id") idRecinto: Long, @Body recinto: RecintoEscrituraDto): RecintoApiDto

    // Reemplaza el horario semanal completo
    @PUT("api/recintos/{id}/horarios")
    suspend fun reemplazarHorarios(@Path("id") idRecinto: Long, @Body horarios: List<HorarioApiDto>): List<HorarioApiDto>

    @PATCH("api/recintos/{id}/estado")
    suspend fun cambiarEstado(@Path("id") idRecinto: Long, @Body cambio: CambioEstadoApiDto): RecintoApiDto

    @POST("api/recintos/{id}/aperturas")
    suspend fun programarApertura(@Path("id") idRecinto: Long, @Body apertura: AperturaApiDto): AperturaLecturaDto

    @POST("api/eventos")
    suspend fun publicarEvento(@Body evento: EventoEscrituraDto): EventoApiDto

    // Solo ADMIN
    @PATCH("api/eventos/{id}/moderacion")
    suspend fun moderarEvento(@Path("id") idEvento: Long, @Body moderacion: ModeracionApiDto): EventoApiDto
}
