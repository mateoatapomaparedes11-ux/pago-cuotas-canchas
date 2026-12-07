package com.canchas.service;

import com.canchas.config.DatabaseConfig;
import com.canchas.model.Cancha;
import com.canchas.model.CuotaPago;
import com.canchas.model.Deporte;
import com.canchas.model.EstadoCancha;
import com.canchas.model.EstadoCuota;
import com.canchas.model.EstadoReserva;
import com.canchas.model.Reserva;
import com.canchas.model.Usuario;
import com.canchas.repository.CanchaRepository;
import com.canchas.repository.CuotaPagoRepository;
import com.canchas.repository.DataAccessException;
import com.canchas.repository.DeporteRepository;
import com.canchas.repository.ReservaRepository;
import com.canchas.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Servicio de negocio para gestionar reservas de canchas, validar reglas por deporte,
 * evitar cruces de horario y generar cuotas equitativas por participante.
 */
public class ReservaService {

    private static final BigDecimal UN_CENTAVO = new BigDecimal("0.01");
    private static final BigDecimal MINUTOS_POR_HORA = BigDecimal.valueOf(60);

    private final DatabaseConfig databaseConfig;
    private final DeporteRepository deporteRepository;
    private final CanchaRepository canchaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ReservaRepository reservaRepository;
    private final CuotaPagoRepository cuotaPagoRepository;

    public ReservaService(DatabaseConfig databaseConfig,
                          DeporteRepository deporteRepository,
                          CanchaRepository canchaRepository,
                          UsuarioRepository usuarioRepository,
                          ReservaRepository reservaRepository,
                          CuotaPagoRepository cuotaPagoRepository) {
        this.databaseConfig = Objects.requireNonNull(databaseConfig, "databaseConfig es obligatorio");
        this.deporteRepository = Objects.requireNonNull(deporteRepository, "deporteRepository es obligatorio");
        this.canchaRepository = Objects.requireNonNull(canchaRepository, "canchaRepository es obligatorio");
        this.usuarioRepository = Objects.requireNonNull(usuarioRepository, "usuarioRepository es obligatorio");
        this.reservaRepository = Objects.requireNonNull(reservaRepository, "reservaRepository es obligatorio");
        this.cuotaPagoRepository = Objects.requireNonNull(cuotaPagoRepository, "cuotaPagoRepository es obligatorio");
    }

    /**
     * Verifica si una cancha está operativa y libre de cruces de horario para la fecha y rango indicados.
     */
    public boolean verificarDisponibilidad(long canchaId, LocalDate fecha, LocalTime horaInicio, LocalTime horaFin) {
        validarRangoHorario(fecha, horaInicio, horaFin);
        Cancha cancha = canchaRepository.buscarPorId(canchaId)
                .orElseThrow(() -> new BusinessException("No existe la cancha con id=" + canchaId));
        if (cancha.getEstado() != EstadoCancha.DISPONIBLE) {
            return false;
        }
        return !reservaRepository.existeCruceHorario(canchaId, fecha, horaInicio, horaFin, null);
    }

    /**
     * Calcula la duración en horas decimales (escala 2) entre {@code horaInicio} y {@code horaFin}.
     */
    public BigDecimal calcularHorasDuracion(LocalTime horaInicio, LocalTime horaFin) {
        if (horaInicio == null || horaFin == null || !horaFin.isAfter(horaInicio)) {
            throw new BusinessException("La hora de fin debe ser posterior a la hora de inicio");
        }
        long minutos = Duration.between(horaInicio, horaFin).toMinutes();
        return BigDecimal.valueOf(minutos).divide(MINUTOS_POR_HORA, 2, RoundingMode.HALF_UP);
    }

    /**
     * Calcula el monto total usando la tarifa por hora del deporte obtenida desde la base de datos.
     */
    public BigDecimal calcularMontoTotal(Deporte deporte, LocalTime horaInicio, LocalTime horaFin) {
        Objects.requireNonNull(deporte, "deporte es obligatorio");
        if (deporte.getTarifaHora() == null || deporte.getTarifaHora().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("La tarifa por hora del deporte debe ser positiva");
        }
        BigDecimal horas = calcularHorasDuracion(horaInicio, horaFin);
        return deporte.getTarifaHora().multiply(horas).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Divide {@code montoTotal} entre {@code cantidadParticipantes} con escala de 2 decimales,
     * repartiendo cualquier residuo de centavos (+0.01) entre los primeros participantes para que
     * la suma de todas las cuotas coincida exactamente con el monto total.
     */
    public List<BigDecimal> calcularCuotasIndividuales(BigDecimal montoTotal, int cantidadParticipantes) {
        if (montoTotal == null || montoTotal.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("El monto total debe ser mayor que cero para calcular cuotas");
        }
        if (cantidadParticipantes <= 0) {
            throw new BusinessException("La cantidad de participantes debe ser mayor que cero");
        }

        BigDecimal totalNormalizado = montoTotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal divisor = BigDecimal.valueOf(cantidadParticipantes);
        BigDecimal cuotaBase = totalNormalizado.divide(divisor, 2, RoundingMode.DOWN);
        BigDecimal sumaBase = cuotaBase.multiply(divisor);
        int centavosRestantes = totalNormalizado.subtract(sumaBase).movePointRight(2).intValueExact();

        List<BigDecimal> cuotas = new ArrayList<>(cantidadParticipantes);
        for (int i = 0; i < cantidadParticipantes; i++) {
            BigDecimal cuota = (i < centavosRestantes) ? cuotaBase.add(UN_CENTAVO) : cuotaBase;
            cuotas.add(cuota);
        }
        return cuotas;
    }

    /**
     * Crea una reserva validando disponibilidad, reglas del deporte desde BD, participantes
     * (incluyendo siempre al organizador) y generando las cuotas individuales dentro de una transacción.
     */
    public ResultadoReserva crearReserva(SolicitudReserva solicitud) {
        validarSolicitudBasica(solicitud);
        List<Long> participantesIds = consolidarParticipantesConOrganizador(
                solicitud.organizadorId(), solicitud.participanteIds());

        try {
            return databaseConfig.executeInTransaction(conn -> {
                Cancha cancha = canchaRepository.buscarPorIdParaActualizar(conn, solicitud.canchaId())
                        .orElseThrow(() -> new BusinessException(
                                "No existe la cancha con id=" + solicitud.canchaId()));

                if (cancha.getEstado() != EstadoCancha.DISPONIBLE) {
                    throw new BusinessException(
                            "La cancha '%s' no está disponible (estado actual: %s)"
                                    .formatted(cancha.getNombre(), cancha.getEstado()));
                }

                Deporte deporte = deporteRepository.buscarPorId(conn, cancha.getDeporteId())
                        .orElseThrow(() -> new BusinessException(
                                "No se encontró el deporte asociado a la cancha id=" + cancha.getId()));

                if (!deporte.isActivo()) {
                    throw new BusinessException("El deporte '%s' no está activo".formatted(deporte.getNombre()));
                }

                int totalParticipantes = participantesIds.size();
                if (!deporte.admiteCantidadParticipantes(totalParticipantes)) {
                    throw new BusinessException(
                            "El deporte '%s' requiere entre %d y %d participantes (recibidos: %d)"
                                    .formatted(deporte.getNombre(),
                                            deporte.getMinParticipantes(),
                                            deporte.getMaxParticipantes(),
                                            totalParticipantes));
                }

                boolean hayCruce = reservaRepository.existeCruceHorario(
                        conn, cancha.getId(), solicitud.fecha(), solicitud.horaInicio(), solicitud.horaFin(), null);
                if (hayCruce) {
                    throw new BusinessException(
                            "Ya existe una reserva activa que se cruza en '%s' el %s entre %s y %s"
                                    .formatted(cancha.getNombre(), solicitud.fecha(),
                                            solicitud.horaInicio(), solicitud.horaFin()));
                }

                validarUsuariosActivos(conn, participantesIds);

                BigDecimal horasDuracion = calcularHorasDuracion(solicitud.horaInicio(), solicitud.horaFin());
                BigDecimal montoTotal = calcularMontoTotal(deporte, solicitud.horaInicio(), solicitud.horaFin());
                List<BigDecimal> montosCuotas = calcularCuotasIndividuales(montoTotal, totalParticipantes);

                Reserva reserva = new Reserva();
                reserva.setCanchaId(cancha.getId());
                reserva.setOrganizadorId(solicitud.organizadorId());
                reserva.setFecha(solicitud.fecha());
                reserva.setHoraInicio(solicitud.horaInicio());
                reserva.setHoraFin(solicitud.horaFin());
                reserva.setHorasDuracion(horasDuracion);
                reserva.setCantidadParticipantes(totalParticipantes);
                reserva.setMontoTotal(montoTotal);
                reserva.setEstado(EstadoReserva.PENDIENTE);
                reserva.setObservaciones(solicitud.observaciones());

                Reserva reservaGuardada = reservaRepository.guardar(conn, reserva);

                List<CuotaPago> cuotasPorGuardar = new ArrayList<>(totalParticipantes);
                for (int i = 0; i < totalParticipantes; i++) {
                    CuotaPago cuota = new CuotaPago();
                    cuota.setReservaId(reservaGuardada.getId());
                    cuota.setParticipanteId(participantesIds.get(i));
                    cuota.setMontoCuota(montosCuotas.get(i));
                    cuota.setEstado(EstadoCuota.PENDIENTE);
                    cuotasPorGuardar.add(cuota);
                }

                List<CuotaPago> cuotasGuardadas = cuotaPagoRepository.insertarTodas(conn, cuotasPorGuardar);
                return new ResultadoReserva(reservaGuardada, deporte, cancha, cuotasGuardadas);
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error transaccional al crear la reserva", e);
        }
    }

    /**
     * Cancela una reserva existente liberando la franja horaria.
     */
    public Reserva cancelarReserva(long reservaId) {
        try {
            return databaseConfig.executeInTransaction(conn -> {
                Reserva reserva = reservaRepository.buscarPorIdParaActualizar(conn, reservaId)
                        .orElseThrow(() -> new BusinessException("No existe la reserva con id=" + reservaId));
                if (reserva.getEstado() == EstadoReserva.CANCELADA) {
                    throw new BusinessException("La reserva id=" + reservaId + " ya se encuentra cancelada");
                }
                reservaRepository.actualizarEstado(conn, reservaId, EstadoReserva.CANCELADA);
                reserva.setEstado(EstadoReserva.CANCELADA);
                return reserva;
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error transaccional al cancelar reserva id=" + reservaId, e);
        }
    }

    /**
     * Elimina definitivamente una reserva junto con sus cuotas dentro de una transacción.
     * Se conserva la historia de recaudación: si existe al menos una cuota pagada,
     * la operación se rechaza y se sugiere cancelar la reserva.
     */
    public Reserva eliminarReserva(long reservaId) {
        try {
            return databaseConfig.executeInTransaction(conn -> {
                Reserva reserva = reservaRepository.buscarPorIdParaActualizar(conn, reservaId)
                        .orElseThrow(() -> new BusinessException("No existe la reserva con id=" + reservaId));

                long cuotasPagadas = cuotaPagoRepository.contarPagadasPorReserva(conn, reservaId);
                if (cuotasPagadas > 0) {
                    throw new BusinessException(
                            ("No se puede eliminar la reserva #%d porque tiene %d cuota(s) pagada(s); "
                                    + "use «Cancelar reserva» para liberar el horario sin borrar la recaudación.")
                                    .formatted(reservaId, cuotasPagadas));
                }

                cuotaPagoRepository.eliminarPorReserva(conn, reservaId);
                if (!reservaRepository.eliminar(conn, reservaId)) {
                    throw new BusinessException("No fue posible eliminar la reserva id=" + reservaId);
                }
                return reserva;
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error transaccional al eliminar reserva id=" + reservaId, e);
        }
    }

    public Optional<Reserva> buscarReservaPorId(long reservaId) {
        return reservaRepository.buscarPorId(reservaId);
    }

    public List<Reserva> listarReservasPorFecha(LocalDate fecha) {
        if (fecha == null) {
            throw new BusinessException("La fecha de consulta es obligatoria");
        }
        return reservaRepository.listarPorFecha(fecha);
    }

    public List<Reserva> listarTodasLasReservas() {
        return reservaRepository.listarTodas();
    }

    private void validarSolicitudBasica(SolicitudReserva solicitud) {
        if (solicitud == null) {
            throw new BusinessException("La solicitud de reserva no puede ser nula");
        }
        if (solicitud.canchaId() == null) {
            throw new BusinessException("Debe seleccionar una cancha");
        }
        if (solicitud.organizadorId() == null) {
            throw new BusinessException("Debe indicar el usuario organizador");
        }
        validarRangoHorario(solicitud.fecha(), solicitud.horaInicio(), solicitud.horaFin());
    }

    private static void validarRangoHorario(LocalDate fecha, LocalTime horaInicio, LocalTime horaFin) {
        if (fecha == null) {
            throw new BusinessException("La fecha de la reserva es obligatoria");
        }
        if (horaInicio == null || horaFin == null) {
            throw new BusinessException("La hora de inicio y hora de fin son obligatorias");
        }
        if (!horaFin.isAfter(horaInicio)) {
            throw new BusinessException("La hora de fin debe ser posterior a la hora de inicio");
        }
    }

    private static List<Long> consolidarParticipantesConOrganizador(Long organizadorId, List<Long> participanteIds) {
        Set<Long> ordenados = new LinkedHashSet<>();
        ordenados.add(organizadorId);

        if (participanteIds != null) {
            Set<Long> vistosEnEntrada = new HashSet<>();
            for (Long participanteId : participanteIds) {
                if (participanteId == null) {
                    throw new BusinessException("La lista de participantes contiene un ID nulo");
                }
                if (!vistosEnEntrada.add(participanteId)) {
                    throw new BusinessException("Participante duplicado en la solicitud: id=" + participanteId);
                }
                ordenados.add(participanteId);
            }
        }
        return List.copyOf(ordenados);
    }

    private void validarUsuariosActivos(java.sql.Connection conn, List<Long> participantesIds) {
        List<Usuario> encontrados = usuarioRepository.buscarPorIds(conn, participantesIds);
        Map<Long, Usuario> porId = encontrados.stream()
                .collect(Collectors.toMap(Usuario::getId, Function.identity()));

        for (Long id : participantesIds) {
            Usuario usuario = porId.get(id);
            if (usuario == null) {
                throw new BusinessException("No existe el usuario participante con id=" + id);
            }
            if (!usuario.isActivo()) {
                throw new BusinessException(
                        "El usuario '%s' (id=%d) se encuentra inactivo".formatted(usuario.getNombreCompleto(), id));
            }
        }
    }
}
