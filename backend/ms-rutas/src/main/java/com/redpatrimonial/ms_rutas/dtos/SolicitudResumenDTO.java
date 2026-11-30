package com.redpatrimonial.ms_rutas.dtos;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Vista plana de una solicitud de guía junto con su última asignación, pensada para la app móvil.
 * estado combina la solicitud y la respuesta del guía:
 * - PENDIENTE: esperando que el encargado asigne un guía
 * - ASIGNADA: hay guía asignado y aún no responde
 * - ACEPTADA: el guía confirmó el recorrido
 * - RECHAZADA: el encargado rechazó la solicitud
 * idGuia solo viene informado en ASIGNADA y ACEPTADA.
 */
public record SolicitudResumenDTO(
        Long id,
        Long idSalida,
        Long idDocente,
        Long idRecinto,
        Long idRuta,
        LocalDate fecha,
        LocalTime horaInicio,
        Integer tamanoGrupo,
        String comentario,
        String estado,
        Long idGuia,
        LocalDateTime fechaSolicitud
) {
}
