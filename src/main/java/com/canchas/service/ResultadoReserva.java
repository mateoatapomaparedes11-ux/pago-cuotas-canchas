package com.canchas.service;

import com.canchas.model.Cancha;
import com.canchas.model.CuotaPago;
import com.canchas.model.Deporte;
import com.canchas.model.Reserva;

import java.util.List;

/**
 * Resultado completo tras crear una reserva junto con las cuotas generadas por participante.
 */
public record ResultadoReserva(
        Reserva reserva,
        Deporte deporte,
        Cancha cancha,
        List<CuotaPago> cuotas
) {
}
