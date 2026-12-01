package com.example.redpatrimonial.network.dto

/**
 * Cuerpos de las escrituras hacia ms-recintos. Todas requieren token (lo agrega AuthInterceptor).
 */

// POST /api/recintos y PUT /api/recintos/{id}
data class RecintoEscrituraDto(
    val nombreOficial: String,
    val idComuna: Long,
    val idTipo: Long,
    val idEncargado: Long?,
    val idAdminRegistro: Long?,
    val direccion: String,
    val latitud: Double,
    val longitud: Double,
    val resenaHistorica: String,
    val categoria: String,
    val estilo: String,
    val siglo: String
)

// POST /api/comunas
data class NuevaComunaDto(val nombre: String)

// PATCH /api/recintos/{id}/estado
data class CambioEstadoApiDto(
    val estado: String,
    val idUsuario: Long
)

// POST /api/recintos/{id}/aperturas. Fecha "AAAA-MM-DD", horas "HH:MM"
data class AperturaApiDto(
    val fecha: String,
    val horaInicio: String,
    val horaFin: String,
    val motivo: String,
    val idUsuario: Long
)

// POST /api/eventos. fechaInicio "AAAA-MM-DDTHH:MM:00"
data class EventoEscrituraDto(
    val idRecinto: Long,
    val idAutor: Long,
    val titulo: String,
    val descripcion: String,
    val tipo: String,
    val fechaInicio: String
)

// PATCH /api/eventos/{id}/moderacion. accion: APROBAR u OCULTAR
data class ModeracionApiDto(
    val accion: String,
    val idAdmin: Long,
    val motivo: String?
)
