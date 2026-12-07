package com.canchas.service;

import com.canchas.model.EstadoCuota;
import com.canchas.model.MedioPago;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Detalle legible de la cuota de un participante dentro de una reserva.
 */
public record DetalleCuotaParticipante(
        Long cuotaId,
        Long participanteId,
        String nombreParticipante,
        String emailParticipante,
        BigDecimal montoCuota,
        EstadoCuota estado,
        LocalDateTime fechaPago,
        MedioPago medioPago,
        String numeroOperacion
) {
}
