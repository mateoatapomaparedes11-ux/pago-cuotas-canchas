package com.canchas.service;

import com.canchas.model.EstadoReserva;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Resumen consolidado del estado de pagos y recaudación de una reserva.
 */
public record ResumenPagosReserva(
        Long reservaId,
        String nombreCancha,
        String nombreDeporte,
        LocalDate fecha,
        LocalTime horaInicio,
        LocalTime horaFin,
        EstadoReserva estadoReserva,
        BigDecimal montoTotal,
        BigDecimal recaudado,
        BigDecimal pendiente,
        int totalParticipantes,
        int cuotasPagadas,
        int cuotasPendientes,
        List<DetalleCuotaParticipante> pagados,
        List<DetalleCuotaParticipante> faltanPorPagar
) {
}
