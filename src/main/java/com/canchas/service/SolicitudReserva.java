package com.canchas.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Datos de entrada para registrar una nueva reserva con sus participantes.
 * El organizador siempre se incluye automáticamente como participante.
 */
public record SolicitudReserva(
        Long canchaId,
        Long organizadorId,
        LocalDate fecha,
        LocalTime horaInicio,
        LocalTime horaFin,
        List<Long> participanteIds,
        String observaciones
) {
}
