package com.canchas.service;

import com.canchas.config.DatabaseConfig;
import com.canchas.model.Cancha;
import com.canchas.model.CuotaPago;
import com.canchas.model.Deporte;
import com.canchas.model.EstadoCancha;
import com.canchas.model.EstadoCuota;
import com.canchas.model.EstadoReserva;
import com.canchas.model.MedioPago;
import com.canchas.model.Reserva;
import com.canchas.model.Usuario;
import com.canchas.repository.CanchaRepository;
import com.canchas.repository.CuotaPagoRepository;
import com.canchas.repository.DeporteRepository;
import com.canchas.repository.ReservaRepository;
import com.canchas.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CuotaPagoServiceTest {

    private Deporte fronton;
    private Cancha canchaFronton;
    private Reserva reserva;
    private Map<Long, CuotaPago> cuotas;
    private Map<Long, Usuario> usuarios;
    private CuotaPagoService cuotaPagoService;

    @BeforeEach
    void setUp() {
        fronton = new Deporte(3L, "Frontón", new BigDecimal("30.00"), 2, 4, true, null);
        canchaFronton = new Cancha(4L, 3L, "Cancha Frontón 1", "Zona Raquetas", EstadoCancha.DISPONIBLE, null);
        reserva = new Reserva(10L, 4L, 1L, LocalDate.now().plusDays(1),
                LocalTime.of(9, 0), LocalTime.of(10, 0),
                new BigDecimal("1.00"), 2, new BigDecimal("30.00"),
                EstadoReserva.PENDIENTE, null, null);

        cuotas = new LinkedHashMap<>();
        cuotas.put(100L, new CuotaPago(100L, 10L, 1L, new BigDecimal("15.00"), EstadoCuota.PENDIENTE, null, null, null, null));
        cuotas.put(101L, new CuotaPago(101L, 10L, 2L, new BigDecimal("15.00"), EstadoCuota.PENDIENTE, null, null, null, null));

        usuarios = Map.of(
                1L, new Usuario(1L, "Mateo Quispe", "mateo@correo.com", "987654323", "71000003", true, null),
                2L, new Usuario(2L, "Sofía Rojas", "sofia@correo.com", "987654324", "71000004", true, null)
        );

        DatabaseConfig stubDb = new DatabaseConfig("jdbc:postgresql://localhost:5432/test", "u", "p") {
            @Override
            public <T> T executeInTransaction(SqlWork<T> work) throws java.sql.SQLException {
                return work.execute(null);
            }

            @Override
            public <T> T executeWithConnection(SqlWork<T> work) throws java.sql.SQLException {
                return work.execute(null);
            }
        };

        CuotaPagoRepository cuotaRepo = new CuotaPagoRepository() {
            @Override
            public Optional<CuotaPago> buscarPorId(Connection conn, long cuotaId) {
                return Optional.ofNullable(cuotas.get(cuotaId));
            }

            @Override
            public Optional<CuotaPago> buscarPorIdParaActualizar(Connection conn, long cuotaId) {
                return Optional.ofNullable(cuotas.get(cuotaId));
            }

            @Override
            public Optional<CuotaPago> buscarPorReservaYParticipanteParaActualizar(Connection conn, long reservaId, long participanteId) {
                return cuotas.values().stream()
                        .filter(c -> c.getReservaId() == reservaId && c.getParticipanteId() == participanteId)
                        .findFirst();
            }

            @Override
            public List<CuotaPago> listarPorReserva(Connection conn, long reservaId) {
                return cuotas.values().stream().filter(c -> c.getReservaId() == reservaId).toList();
            }

            @Override
            public boolean registrarPago(Connection conn, long cuotaId, LocalDateTime fechaPago,
                                         MedioPago medioPago, String numeroOperacion) {
                CuotaPago c = cuotas.get(cuotaId);
                if (c == null || c.getEstado() != EstadoCuota.PENDIENTE) return false;
                c.setEstado(EstadoCuota.PAGADO);
                c.setFechaPago(fechaPago);
                c.setMedioPago(medioPago);
                c.setNumeroOperacion(numeroOperacion);
                return true;
            }

            @Override
            public long contarPendientesPorReserva(Connection conn, long reservaId) {
                return cuotas.values().stream()
                        .filter(c -> c.getReservaId() == reservaId && c.getEstado() == EstadoCuota.PENDIENTE)
                        .count();
            }
        };

        ReservaRepository reservaRepo = new ReservaRepository() {
            @Override
            public Optional<Reserva> buscarPorId(Connection conn, long id) {
                return id == 10L ? Optional.of(reserva) : Optional.empty();
            }

            @Override
            public Optional<Reserva> buscarPorIdParaActualizar(Connection conn, long id) {
                return id == 10L ? Optional.of(reserva) : Optional.empty();
            }

            @Override
            public boolean actualizarEstado(Connection conn, long reservaId, EstadoReserva nuevoEstado) {
                if (reservaId == 10L) {
                    reserva.setEstado(nuevoEstado);
                    return true;
                }
                return false;
            }
        };

        CanchaRepository canchaRepo = new CanchaRepository() {
            @Override
            public Optional<Cancha> buscarPorId(Connection conn, long id) {
                return id == 4L ? Optional.of(canchaFronton) : Optional.empty();
            }
        };

        DeporteRepository deporteRepo = new DeporteRepository() {
            @Override
            public Optional<Deporte> buscarPorId(Connection conn, long id) {
                return id == 3L ? Optional.of(fronton) : Optional.empty();
            }
        };

        UsuarioRepository usuarioRepo = new UsuarioRepository() {
            @Override
            public List<Usuario> buscarPorIds(Connection conn, Collection<Long> ids) {
                return ids.stream().map(usuarios::get).filter(java.util.Objects::nonNull).toList();
            }
        };

        cuotaPagoService = new CuotaPagoService(stubDb, cuotaRepo, reservaRepo, canchaRepo, deporteRepo, usuarioRepo);
    }

    @Test
    void pagoParcialMantienePendienteYUltimoPagoConfirmaAutomaticamente() {
        CuotaPago primera = cuotaPagoService.registrarPagoPorParticipante(
                10L, 1L, MedioPago.YAPE, "YP-1001", LocalDateTime.now());
        assertEquals(EstadoCuota.PAGADO, primera.getEstado());
        assertEquals(EstadoReserva.PENDIENTE, reserva.getEstado());

        ResumenPagosReserva resumenParcial = cuotaPagoService.consultarEstadoPagos(10L);
        assertEquals(new BigDecimal("15.00"), resumenParcial.recaudado());
        assertEquals(new BigDecimal("15.00"), resumenParcial.pendiente());
        assertEquals(1, resumenParcial.pagados().size());
        assertEquals(1, resumenParcial.faltanPorPagar().size());

        CuotaPago segunda = cuotaPagoService.registrarPago(101L, MedioPago.EFECTIVO, "   ", LocalDateTime.now());
        assertEquals(EstadoCuota.PAGADO, segunda.getEstado());
        assertNull(segunda.getNumeroOperacion());
        assertEquals(EstadoReserva.CONFIRMADA, reserva.getEstado());

        ResumenPagosReserva resumenFinal = cuotaPagoService.consultarEstadoPagos(10L);
        assertEquals(new BigDecimal("30.00"), resumenFinal.recaudado());
        assertEquals(new BigDecimal("0.00"), resumenFinal.pendiente());
        assertEquals(EstadoReserva.CONFIRMADA, resumenFinal.estadoReserva());
    }

    @Test
    void exigeNumeroDeOperacionParaMediosDigitales() {
        assertThrows(BusinessException.class, () ->
                cuotaPagoService.registrarPago(100L, MedioPago.PLIN, "", LocalDateTime.now()));
    }

    @Test
    void rechazaPagoEnReservaCancelada() {
        reserva.setEstado(EstadoReserva.CANCELADA);
        assertThrows(BusinessException.class, () ->
                cuotaPagoService.registrarPago(100L, MedioPago.EFECTIVO, null, LocalDateTime.now()));
    }
}
