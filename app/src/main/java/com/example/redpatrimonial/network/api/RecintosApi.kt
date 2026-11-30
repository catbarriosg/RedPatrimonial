package com.example.redpatrimonial.network.api

import com.example.redpatrimonial.network.dto.EventoApiDto
import com.example.redpatrimonial.network.dto.HorarioApiDto
import com.example.redpatrimonial.network.dto.RecintoApiDto
import retrofit2.http.GET
import retrofit2.http.Path

/**
 * Endpoints de ms-recintos (puerto 8081) que usa la app.
 * Retrofit genera la implementación: cada función hace la petición HTTP y convierte el JSON con Gson.
 * Las lecturas del catálogo son públicas (no necesitan token).
 */
interface RecintosApi {

    // Solo recintos activos, ordenados por nombre
    @GET("api/recintos")
    suspend fun listarRecintos(): List<RecintoApiDto>

    @GET("api/recintos/{id}/horarios")
    suspend fun listarHorarios(@Path("id") idRecinto: Long): List<HorarioApiDto>

    // Solo eventos visibles
    @GET("api/eventos")
    suspend fun listarEventos(): List<EventoApiDto>

    // Visibles y ocultos (moderación del admin): requiere token
    @GET("api/eventos/todos")
    suspend fun listarTodosLosEventos(): List<EventoApiDto>
}
