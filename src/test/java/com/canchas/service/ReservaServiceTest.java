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
import com.canchas.repository.DeporteRepository;
import com.canchas.repository.ReservaRepository;
import com.canchas.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReservaServiceTest {

    private Deporte futbol;
    private Deporte basquet;
    private Cancha canchaFutbol;
    private Reserva reservaExistente;
    private Map<Long, Usuario> usuarios;
    private boolean simularCruceHorario;
    private long cuotasPagadas;
    private boolean reservaEliminada;
    private boolean cuotasEliminadas;
    private List<Reserva> reservasGuardadas;
    private List<CuotaPago> cuotasGuardadas;
    private ReservaService reservaService;

    @BeforeEach
    void setUp() {
        futbol = new Deporte(1L, "Fútbol", new BigDecimal("80.00"), 10, 14, true, null);
        basquet = new Deporte(2L, "Básquet", new BigDecimal("50.00"), 6, 10, true, null);
        canchaFutbol = new Cancha(1L, 1L, "Cancha Fútbol Norte", "Sector A", EstadoCancha.DISPONIBLE, null);
        reservaExistente = new Reserva(10L, 1L, 1L, LocalDate.now().plusDays(3),
                LocalTime.of(18, 0), LocalTime.of(20, 0),
                new BigDecimal("2.00"), 10, new BigDecimal("160.00"),
                EstadoReserva.PENDIENTE, null, null);

        usuarios = new HashMap<>();
        for (long i = 1; i <= 12; i++) {
            usuarios.put(i, new Usuario(i, "Jugador " + i, "j" + i + "@correo.com", "99900000" + i, "7000000" + i, true, null));
        }
        simularCruceHorario = false;
        cuotasPagadas = 0;
        reservaEliminada = false;
        cuotasEliminadas = false;
        reservasGuardadas = new ArrayList<>();
        cuotasGuardadas = new ArrayList<>();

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

        DeporteRepository deporteRepo = new DeporteRepository() {
            @Override
            public Optional<Deporte> buscarPorId(Connection conn, long id) {
                if (id == 1L) return Optional.of(futbol);
                if (id == 2L) return Optional.of(basquet);
                return Optional.empty();
            }
        };

        CanchaRepository canchaRepo = new CanchaRepository() {
            @Override
            public Optional<Cancha> buscarPorId(long id) {
                return (id == 1L) ? Optional.of(canchaFutbol) : Optional.empty();
            }

            @Override
            public Optional<Cancha> buscarPorIdParaActualizar(Connection conn, long id) {
                return (id == 1L) ? Optional.of(canchaFutbol) : Optional.empty();
            }
        };

        UsuarioRepository usuarioRepo = new UsuarioRepository() {
            @Override
            public List<Usuario> buscarPorIds(Connection conn, Collection<Long> ids) {
                return ids.stream().map(usuarios::get).filter(java.util.Objects::nonNull).toList();
            }
        };

        ReservaRepository reservaRepo = new ReservaRepository() {
            @Override
            public boolean existeCruceHorario(long canchaId, LocalDate fecha, LocalTime horaInicio,
                                              LocalTime horaFin, Long excluirReservaId) {
                return simularCruceHorario;
            }

            @Override
            public boolean existeCruceHorario(Connection conn, long canchaId, LocalDate fecha, LocalTime horaInicio,
                                              LocalTime horaFin, Long excluirReservaId) {
                return simularCruceHorario;
            }

            @Override
            public Reserva guardar(Connection conn, Reserva reserva) {
                reserva.setId((long) (reservasGuardadas.size() + 1));
                reservasGuardadas.add(reserva);
                return reserva;
            }

            @Override
            public Optional<Reserva> buscarPorIdParaActualizar(Connection conn, long id) {
                return id == 10L ? Optional.of(reservaExistente) : Optional.empty();
            }

            @Override
            public boolean actualizarEstado(Connection conn, long reservaId, EstadoReserva nuevoEstado) {
                if (reservaId == 10L) {
                    reservaExistente.setEstado(nuevoEstado);
                    return true;
                }
                return false;
            }

            @Override
            public boolean eliminar(Connection conn, long reservaId) {
                if (reservaId == 10L) {
                    reservaEliminada = true;
                    return true;
                }
                return false;
            }
        };

        CuotaPagoRepository cuotaRepo = new CuotaPagoRepository() {
            @Override
            public List<CuotaPago> insertarTodas(Connection conn, List<CuotaPago> cuotas) {
                long seq = cuotasGuardadas.size() + 1L;
                for (CuotaPago cuota : cuotas) {
                    cuota.setId(seq++);
                    cuotasGuardadas.add(cuota);
                }
                return cuotas;
            }

            @Override
            public long contarPagadasPorReserva(Connection conn, long reservaId) {
                return cuotasPagadas;
            }

            @Override
            public int eliminarPorReserva(Connection conn, long reservaId) {
                cuotasEliminadas = true;
                return 0;
            }
        };

        reservaService = new ReservaService(stubDb, deporteRepo, canchaRepo, usuarioRepo, reservaRepo, cuotaRepo);
    }

    @Test
    void calcularMontoTotalUsaTarifaDeBD() {
        BigDecimal totalFutbol = reservaService.calcularMontoTotal(futbol, LocalTime.of(18, 0), LocalTime.of(20, 0));
        BigDecimal totalBasquet = reservaService.calcularMontoTotal(basquet, LocalTime.of(18, 0), LocalTime.of(19, 30));

        assertEquals(new BigDecimal("160.00"), totalFutbol);
        assertEquals(new BigDecimal("75.00"), totalBasquet);
    }

    @Test
    void calcularCuotasSinDescuadrarCentavos() {
        List<BigDecimal> cuotas = reservaService.calcularCuotasIndividuales(new BigDecimal("100.00"), 6);

        assertEquals(6, cuotas.size());
        BigDecimal suma = cuotas.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(new BigDecimal("100.00"), suma);
        assertEquals(new BigDecimal("16.67"), cuotas.get(0));
        assertEquals(new BigDecimal("16.66"), cuotas.get(5));
    }

    @Test
    void crearReservaIncluyeAlOrganizadorYGeneraCuotas() {
        // Organizador (1) + 9 invitados = 10 participantes (mínimo de Fútbol)
        SolicitudReserva solicitud = new SolicitudReserva(
                1L, 1L, LocalDate.now().plusDays(1),
                LocalTime.of(18, 0), LocalTime.of(20, 0),
                List.of(2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L),
                "Partido semanal"
        );

        ResultadoReserva resultado = reservaService.crearReserva(solicitud);

        assertEquals(EstadoReserva.PENDIENTE, resultado.reserva().getEstado());
        assertEquals(10, resultado.reserva().getCantidadParticipantes());
        assertEquals(new BigDecimal("160.00"), resultado.reserva().getMontoTotal());
        assertEquals(10, resultado.cuotas().size());
        assertTrue(resultado.cuotas().stream().allMatch(c ->
                c.getEstado() == EstadoCuota.PENDIENTE
                        && c.getMontoCuota().compareTo(new BigDecimal("16.00")) == 0));
        assertTrue(resultado.cuotas().stream().anyMatch(c -> c.getParticipanteId().equals(1L)));
    }

    @Test
    void rechazaReservaFueraDeRangoDeParticipantes() {
        SolicitudReserva solicitud = new SolicitudReserva(
                1L, 1L, LocalDate.now().plusDays(1),
                LocalTime.of(18, 0), LocalTime.of(19, 0),
                List.of(2L, 3L, 4L),
                null
        );

        assertThrows(BusinessException.class, () -> reservaService.crearReserva(solicitud));
    }

    @Test
    void rechazaReservaCuandoHayCruceDeHorario() {
        simularCruceHorario = true;
        assertFalse(reservaService.verificarDisponibilidad(
                1L, LocalDate.now().plusDays(1), LocalTime.of(18, 0), LocalTime.of(20, 0)));

        SolicitudReserva solicitud = new SolicitudReserva(
                1L, 1L, LocalDate.now().plusDays(1),
                LocalTime.of(18, 0), LocalTime.of(20, 0),
                List.of(2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L),
                null
        );

        assertThrows(BusinessException.class, () -> reservaService.crearReserva(solicitud));
    }

    @Test
    void cancelarReservaCambiaEstadoYRechazaDobleCancelacion() {
        Reserva cancelada = reservaService.cancelarReserva(10L);

        assertEquals(EstadoReserva.CANCELADA, cancelada.getEstado());
        assertEquals(EstadoReserva.CANCELADA, reservaExistente.getEstado());
        assertThrows(BusinessException.class, () -> reservaService.cancelarReserva(10L));
    }

    @Test
    void eliminaReservaSinPagosJuntoConSusCuotas() {
        Reserva eliminada = reservaService.eliminarReserva(10L);

        assertEquals(10L, eliminada.getId());
        assertTrue(reservaEliminada);
        assertTrue(cuotasEliminadas);
    }

    @Test
    void noEliminaReservaConCuotasPagadas() {
        cuotasPagadas = 2;

        BusinessException error = assertThrows(BusinessException.class,
                () -> reservaService.eliminarReserva(10L));

        assertTrue(error.getMessage().contains("cuota"));
        assertFalse(reservaEliminada);
        assertFalse(cuotasEliminadas);
    }
}
