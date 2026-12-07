package com.canchas.service;

import com.canchas.config.DatabaseConfig;
import com.canchas.model.Cancha;
import com.canchas.model.CuotaPago;
import com.canchas.model.Deporte;
import com.canchas.model.EstadoCuota;
import com.canchas.model.EstadoReserva;
import com.canchas.model.MedioPago;
import com.canchas.model.Reserva;
import com.canchas.model.Usuario;
import com.canchas.repository.CanchaRepository;
import com.canchas.repository.CuotaPagoRepository;
import com.canchas.repository.DataAccessException;
import com.canchas.repository.DeporteRepository;
import com.canchas.repository.ReservaRepository;
import com.canchas.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Servicio de negocio para el registro de pagos de cuotas, confirmación automática de reservas
 * y consulta del resumen de recaudación por reserva.
 */
public class CuotaPagoService {

    private final DatabaseConfig databaseConfig;
    private final CuotaPagoRepository cuotaPagoRepository;
    private final ReservaRepository reservaRepository;
    private final CanchaRepository canchaRepository;
    private final DeporteRepository deporteRepository;
    private final UsuarioRepository usuarioRepository;

    public CuotaPagoService(DatabaseConfig databaseConfig,
                            CuotaPagoRepository cuotaPagoRepository,
                            ReservaRepository reservaRepository,
                            CanchaRepository canchaRepository,
                            DeporteRepository deporteRepository,
                            UsuarioRepository usuarioRepository) {
        this.databaseConfig = Objects.requireNonNull(databaseConfig, "databaseConfig es obligatorio");
        this.cuotaPagoRepository = Objects.requireNonNull(cuotaPagoRepository, "cuotaPagoRepository es obligatorio");
        this.reservaRepository = Objects.requireNonNull(reservaRepository, "reservaRepository es obligatorio");
        this.canchaRepository = Objects.requireNonNull(canchaRepository, "canchaRepository es obligatorio");
        this.deporteRepository = Objects.requireNonNull(deporteRepository, "deporteRepository es obligatorio");
        this.usuarioRepository = Objects.requireNonNull(usuarioRepository, "usuarioRepository es obligatorio");
    }

    /**
     * Registra el pago de una cuota por su ID y confirma automáticamente la reserva
     * si todas las cuotas quedan en estado {@code PAGADO}.
     */
    public CuotaPago registrarPago(long cuotaId, MedioPago medioPago,
                                   String numeroOperacion, LocalDateTime fechaPago) {
        String opNormalizada = validarYNormalizarDatosPago(medioPago, numeroOperacion);
        LocalDateTime fechaEfectiva = (fechaPago != null) ? fechaPago : LocalDateTime.now();

        try {
            return databaseConfig.executeInTransaction(conn -> {
                CuotaPago referencia = cuotaPagoRepository.buscarPorId(conn, cuotaId)
                        .orElseThrow(() -> new BusinessException("No existe la cuota con id=" + cuotaId));

                Reserva reserva = bloquearYValidarReservaActiva(conn, referencia.getReservaId());
                CuotaPago cuota = cuotaPagoRepository.buscarPorIdParaActualizar(conn, cuotaId)
                        .orElseThrow(() -> new BusinessException("No existe la cuota con id=" + cuotaId));

                return ejecutarPagoYConfirmarSiCompleta(conn, reserva, cuota, fechaEfectiva, medioPago, opNormalizada);
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error transaccional al registrar pago de cuota id=" + cuotaId, e);
        }
    }

    /**
     * Registra el pago de la cuota de un participante dentro de una reserva específica
     * y confirma automáticamente la reserva si se completa el 100% de las cuotas.
     */
    public CuotaPago registrarPagoPorParticipante(long reservaId, long participanteId,
                                                  MedioPago medioPago, String numeroOperacion,
                                                  LocalDateTime fechaPago) {
        String opNormalizada = validarYNormalizarDatosPago(medioPago, numeroOperacion);
        LocalDateTime fechaEfectiva = (fechaPago != null) ? fechaPago : LocalDateTime.now();

        try {
            return databaseConfig.executeInTransaction(conn -> {
                Reserva reserva = bloquearYValidarReservaActiva(conn, reservaId);
                CuotaPago cuota = cuotaPagoRepository
                        .buscarPorReservaYParticipanteParaActualizar(conn, reservaId, participanteId)
                        .orElseThrow(() -> new BusinessException(
                                "El usuario id=%d no tiene una cuota registrada en la reserva id=%d"
                                        .formatted(participanteId, reservaId)));

                return ejecutarPagoYConfirmarSiCompleta(conn, reserva, cuota, fechaEfectiva, medioPago, opNormalizada);
            });
        } catch (SQLException e) {
            throw new DataAccessException(
                    "Error transaccional al registrar pago del participante id=" + participanteId, e);
        }
    }

    /**
     * Consulta el estado consolidado de pagos de una reserva:
     * quiénes ya pagaron, quiénes faltan por pagar, monto recaudado, pendiente y estado actual.
     */
    public ResumenPagosReserva consultarEstadoPagos(long reservaId) {
        try {
            return databaseConfig.executeWithConnection(conn -> {
                Reserva reserva = reservaRepository.buscarPorId(conn, reservaId)
                        .orElseThrow(() -> new BusinessException("No existe la reserva con id=" + reservaId));
                Cancha cancha = canchaRepository.buscarPorId(conn, reserva.getCanchaId())
                        .orElseThrow(() -> new BusinessException("No existe la cancha id=" + reserva.getCanchaId()));
                Deporte deporte = deporteRepository.buscarPorId(conn, cancha.getDeporteId())
                        .orElseThrow(() -> new BusinessException("No existe el deporte id=" + cancha.getDeporteId()));

                List<CuotaPago> cuotas = cuotaPagoRepository.listarPorReserva(conn, reservaId);
                List<Long> participanteIds = cuotas.stream()
                        .map(CuotaPago::getParticipanteId)
                        .distinct()
                        .toList();

                Map<Long, Usuario> usuariosPorId = usuarioRepository.buscarPorIds(conn, participanteIds)
                        .stream()
                        .collect(Collectors.toMap(Usuario::getId, Function.identity()));

                List<DetalleCuotaParticipante> pagados = new ArrayList<>();
                List<DetalleCuotaParticipante> faltanPorPagar = new ArrayList<>();
                BigDecimal recaudado = BigDecimal.ZERO.setScale(2);
                BigDecimal pendiente = BigDecimal.ZERO.setScale(2);

                for (CuotaPago cuota : cuotas) {
                    Usuario usuario = usuariosPorId.get(cuota.getParticipanteId());
                    String nombre = (usuario != null) ? usuario.getNombreCompleto()
                            : "Usuario #" + cuota.getParticipanteId();
                    String email = (usuario != null) ? usuario.getEmail() : null;

                    DetalleCuotaParticipante detalle = new DetalleCuotaParticipante(
                            cuota.getId(),
                            cuota.getParticipanteId(),
                            nombre,
                            email,
                            cuota.getMontoCuota(),
                            cuota.getEstado(),
                            cuota.getFechaPago(),
                            cuota.getMedioPago(),
                            cuota.getNumeroOperacion()
                    );

                    if (cuota.estaPagada()) {
                        pagados.add(detalle);
                        recaudado = recaudado.add(cuota.getMontoCuota());
                    } else {
                        faltanPorPagar.add(detalle);
                        pendiente = pendiente.add(cuota.getMontoCuota());
                    }
                }

                return new ResumenPagosReserva(
                        reserva.getId(),
                        cancha.getNombre(),
                        deporte.getNombre(),
                        reserva.getFecha(),
                        reserva.getHoraInicio(),
                        reserva.getHoraFin(),
                        reserva.getEstado(),
                        reserva.getMontoTotal(),
                        recaudado,
                        pendiente,
                        cuotas.size(),
                        pagados.size(),
                        faltanPorPagar.size(),
                        List.copyOf(pagados),
                        List.copyOf(faltanPorPagar)
                );
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error al consultar estado de pagos de reserva id=" + reservaId, e);
        }
    }

    private Reserva bloquearYValidarReservaActiva(Connection conn, long reservaId) {
        Reserva reserva = reservaRepository.buscarPorIdParaActualizar(conn, reservaId)
                .orElseThrow(() -> new BusinessException("No existe la reserva con id=" + reservaId));
        if (reserva.getEstado() == EstadoReserva.CANCELADA) {
            throw new BusinessException("No se pueden registrar pagos para una reserva cancelada");
        }
        return reserva;
    }

    private CuotaPago ejecutarPagoYConfirmarSiCompleta(Connection conn,
                                                       Reserva reserva,
                                                       CuotaPago cuota,
                                                       LocalDateTime fechaPago,
                                                       MedioPago medioPago,
                                                       String numeroOperacion) {
        if (cuota.getEstado() == EstadoCuota.PAGADO) {
            throw new BusinessException("La cuota id=" + cuota.getId() + " ya se encuentra pagada");
        }

        try {
            boolean actualizado = cuotaPagoRepository.registrarPago(
                    conn, cuota.getId(), fechaPago, medioPago, numeroOperacion);
            if (!actualizado) {
                throw new BusinessException("No fue posible registrar el pago de la cuota id=" + cuota.getId());
            }
        } catch (DataAccessException e) {
            if (e.isUniqueViolation()) {
                throw new BusinessException(
                        "El número de operación '%s' ya fue registrado para el medio %s"
                                .formatted(numeroOperacion, medioPago), e);
            }
            throw e;
        }

        cuota.setEstado(EstadoCuota.PAGADO);
        cuota.setFechaPago(fechaPago);
        cuota.setMedioPago(medioPago);
        cuota.setNumeroOperacion(numeroOperacion);

        long pendientes = cuotaPagoRepository.contarPendientesPorReserva(conn, reserva.getId());
        if (pendientes == 0 && reserva.getEstado() == EstadoReserva.PENDIENTE) {
            reservaRepository.actualizarEstado(conn, reserva.getId(), EstadoReserva.CONFIRMADA);
        }

        return cuota;
    }

    private static String validarYNormalizarDatosPago(MedioPago medioPago, String numeroOperacion) {
        if (medioPago == null) {
            throw new BusinessException("Debe indicar el medio de pago");
        }
        String opNormalizada = (numeroOperacion == null || numeroOperacion.isBlank())
                ? null
                : numeroOperacion.trim();
        if (medioPago != MedioPago.EFECTIVO && opNormalizada == null) {
            throw new BusinessException(
                    "El número de operación es obligatorio para pagos mediante " + medioPago);
        }
        return opNormalizada;
    }
}
