package com.example.redpatrimonial.network.dto

/**
 * Formas del JSON que devuelve ms-recintos. Son distintas a las entidades de Room
 * (por ejemplo, el backend usa Long en los id y objetos anidados para comuna y tipo),
 * por eso se convierten con las funciones de RecintosMapper.kt.
 * Todo es nullable: si el backend omite un campo, Gson deja null en vez de fallar.
 */
data class CatalogoApiDto(
    val id: Long?,
    val nombre: String?
)

data class RecintoApiDto(
    val id: Long?,
    val nombreOficial: String?,
    val comuna: CatalogoApiDto?,
    val tipo: CatalogoApiDto?,
    val idEncargado: Long?,
    val direccion: String?,
    val latitud: Double?,
    val longitud: Double?,
    val resenaHistorica: String?,
    val categoria: String?,
    val estilo: String?,
    val siglo: String?,
    val estadoActual: String?,
    val activo: Boolean?
)

// diaSemana: 1 = lunes ... 7 = domingo. Horas como "09:00:00"
data class HorarioApiDto(
    val diaSemana: Int?,
    val horaApertura: String?,
    val horaCierre: String?
)

data class EventoApiDto(
    val id: Long?,
    val recinto: RecintoApiDto?,
    val idAutor: Long?,
    val titulo: String?,
    val descripcion: String?,
    val tipo: String?,
    val fechaInicio: String?,
    val visibilidad: String?,
    val fechaPublicacion: String?
)

// GET /api/recintos/{id}/aperturas (público) y respuesta de POST. Fecha "AAAA-MM-DD", horas "HH:MM:SS"
data class AperturaLecturaDto(
    val id: Long?,
    val idRecinto: Long?,
    val fecha: String?,
    val horaInicio: String?,
    val horaFin: String?,
    val motivo: String?
)

// GET /api/recintos/{id}/multimedia (público). tipo: IMAGEN, VIDEO o AUDIO
data class MultimediaApiDto(
    val id: Long?,
    val tipo: String?,
    val url: String?,
    val descripcion: String?,
    val orden: Int?
)
