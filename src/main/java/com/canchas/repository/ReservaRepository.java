package com.canchas.repository;

import com.canchas.config.DatabaseConfig;
import com.canchas.model.EstadoReserva;
import com.canchas.model.Reserva;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Repositorio JDBC para reservas de canchas y verificación de disponibilidad horaria.
 */
public class ReservaRepository {

    private static final String SELECT_BASE = """
            SELECT id, cancha_id, organizador_id, fecha, hora_inicio, hora_fin,
                   horas_duracion, cantidad_participantes, monto_total, estado,
                   observaciones, creado_en
            FROM reserva
            """;

    private static final String SQL_EXISTE_CRUCE = """
            SELECT EXISTS (
                SELECT 1
                FROM reserva
                WHERE cancha_id = ?
                  AND fecha = ?
                  AND estado <> 'CANCELADA'
                  AND hora_inicio < ?
                  AND hora_fin > ?
            )
            """;

    private static final String SQL_EXISTE_CRUCE_EXCLUYENDO_ID = """
            SELECT EXISTS (
                SELECT 1
                FROM reserva
                WHERE cancha_id = ?
                  AND fecha = ?
                  AND estado <> 'CANCELADA'
                  AND hora_inicio < ?
                  AND hora_fin > ?
                  AND id <> ?
            )
            """;

    private final DatabaseConfig databaseConfig;

    public ReservaRepository(DatabaseConfig databaseConfig) {
        this.databaseConfig = Objects.requireNonNull(databaseConfig, "databaseConfig es obligatorio");
    }

    protected ReservaRepository() {
        this.databaseConfig = null;
    }

    public boolean existeCruceHorario(long canchaId, LocalDate fecha, LocalTime horaInicio,
                                      LocalTime horaFin, Long excluirReservaId) {
        try {
            return databaseConfig.executeWithConnection(
                    conn -> existeCruceHorario(conn, canchaId, fecha, horaInicio, horaFin, excluirReservaId));
        } catch (SQLException e) {
            throw new DataAccessException("Error al verificar cruces de horario", e);
        }
    }

    public boolean existeCruceHorario(Connection conn, long canchaId, LocalDate fecha, LocalTime horaInicio,
                                      LocalTime horaFin, Long excluirReservaId) {
        String sql = (excluirReservaId == null) ? SQL_EXISTE_CRUCE : SQL_EXISTE_CRUCE_EXCLUYENDO_ID;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, canchaId);
            ps.setDate(2, Date.valueOf(fecha));
            ps.setTime(3, Time.valueOf(horaFin));
            ps.setTime(4, Time.valueOf(horaInicio));
            if (excluirReservaId != null) {
                ps.setLong(5, excluirReservaId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getBoolean(1);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al consultar cruce de horario en BD", e);
        }
    }

    public List<Reserva> buscarCrucesHorario(long canchaId, LocalDate fecha, LocalTime horaInicio, LocalTime horaFin) {
        String sql = SELECT_BASE + """
                WHERE cancha_id = ?
                  AND fecha = ?
                  AND estado <> 'CANCELADA'
                  AND hora_inicio < ?
                  AND hora_fin > ?
                ORDER BY hora_inicio
                """;
        try {
            return databaseConfig.executeWithConnection(conn -> {
                List<Reserva> cruces = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, canchaId);
                    ps.setDate(2, Date.valueOf(fecha));
                    ps.setTime(3, Time.valueOf(horaFin));
                    ps.setTime(4, Time.valueOf(horaInicio));
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            cruces.add(mapRow(rs));
                        }
                    }
                }
                return cruces;
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error al buscar reservas en conflicto de horario", e);
        }
    }

    public Reserva guardar(Reserva reserva) {
        Objects.requireNonNull(reserva, "reserva es obligatoria");
        try {
            return databaseConfig.executeWithConnection(conn -> guardar(conn, reserva));
        } catch (SQLException e) {
            throw new DataAccessException("Error al guardar reserva", e);
        }
    }

    public Reserva guardar(Connection conn, Reserva reserva) {
        String sql = """
                INSERT INTO reserva (
                    cancha_id, organizador_id, fecha, hora_inicio, hora_fin,
                    horas_duracion, cantidad_participantes, monto_total, estado, observaciones
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id, creado_en
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, reserva.getCanchaId());
            ps.setLong(2, reserva.getOrganizadorId());
            ps.setDate(3, Date.valueOf(reserva.getFecha()));
            ps.setTime(4, Time.valueOf(reserva.getHoraInicio()));
            ps.setTime(5, Time.valueOf(reserva.getHoraFin()));
            ps.setBigDecimal(6, reserva.getHorasDuracion());
            ps.setInt(7, reserva.getCantidadParticipantes());
            ps.setBigDecimal(8, reserva.getMontoTotal());
            ps.setString(9, reserva.getEstado().name());
            if (reserva.getObservaciones() == null || reserva.getObservaciones().isBlank()) {
                ps.setNull(10, Types.VARCHAR);
            } else {
                ps.setString(10, reserva.getObservaciones().trim());
            }

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    reserva.setId(rs.getLong("id"));
                    Timestamp creadoEn = rs.getTimestamp("creado_en");
                    reserva.setCreadoEn(creadoEn != null ? creadoEn.toLocalDateTime() : null);
                }
            }
            return reserva;
        } catch (SQLException e) {
            throw new DataAccessException("Error al insertar reserva en base de datos", e);
        }
    }

    public Optional<Reserva> buscarPorId(long id) {
        try {
            return databaseConfig.executeWithConnection(conn -> buscarPorId(conn, id));
        } catch (SQLException e) {
            throw new DataAccessException("Error al buscar reserva por id=" + id, e);
        }
    }

    public Optional<Reserva> buscarPorId(Connection conn, long id) {
        String sql = SELECT_BASE + " WHERE id = ?";
        return buscarUnica(conn, sql, id);
    }

    /**
     * Bloquea la fila de reserva ({@code FOR UPDATE}) dentro de una transacción activa.
     */
    public Optional<Reserva> buscarPorIdParaActualizar(Connection conn, long id) {
        String sql = SELECT_BASE + " WHERE id = ? FOR UPDATE";
        return buscarUnica(conn, sql, id);
    }

    public List<Reserva> listarTodas() {
        String sql = SELECT_BASE + " ORDER BY fecha DESC, hora_inicio ASC, id DESC";
        try {
            return databaseConfig.executeWithConnection(conn -> {
                List<Reserva> reservas = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(sql);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        reservas.add(mapRow(rs));
                    }
                }
                return reservas;
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar reservas", e);
        }
    }

    public List<Reserva> listarPorFecha(LocalDate fecha) {
        String sql = SELECT_BASE + " WHERE fecha = ? ORDER BY hora_inicio, id";
        try {
            return databaseConfig.executeWithConnection(conn -> {
                List<Reserva> reservas = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setDate(1, Date.valueOf(fecha));
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            reservas.add(mapRow(rs));
                        }
                    }
                }
                return reservas;
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar reservas por fecha=" + fecha, e);
        }
    }

    public List<Reserva> listarPorCanchaYFecha(long canchaId, LocalDate fecha) {
        String sql = SELECT_BASE + " WHERE cancha_id = ? AND fecha = ? ORDER BY hora_inicio, id";
        try {
            return databaseConfig.executeWithConnection(conn -> {
                List<Reserva> reservas = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, canchaId);
                    ps.setDate(2, Date.valueOf(fecha));
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            reservas.add(mapRow(rs));
                        }
                    }
                }
                return reservas;
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar reservas por cancha y fecha", e);
        }
    }

    public List<Reserva> listarPorOrganizador(long organizadorId) {
        String sql = SELECT_BASE + " WHERE organizador_id = ? ORDER BY fecha DESC, hora_inicio ASC";
        try {
            return databaseConfig.executeWithConnection(conn -> {
                List<Reserva> reservas = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, organizadorId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            reservas.add(mapRow(rs));
                        }
                    }
                }
                return reservas;
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar reservas del organizador id=" + organizadorId, e);
        }
    }

    public boolean actualizarEstado(long reservaId, EstadoReserva nuevoEstado) {
        try {
            return databaseConfig.executeWithConnection(conn -> actualizarEstado(conn, reservaId, nuevoEstado));
        } catch (SQLException e) {
            throw new DataAccessException("Error al actualizar estado de reserva id=" + reservaId, e);
        }
    }

    public boolean actualizarEstado(Connection conn, long reservaId, EstadoReserva nuevoEstado) {
        String sql = "UPDATE reserva SET estado = ? WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nuevoEstado.name());
            ps.setLong(2, reservaId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Error al actualizar estado de reserva id=" + reservaId, e);
        }
    }

    /**
     * Elimina definitivamente una reserva dentro de una transacción activa.
     * Las cuotas asociadas se eliminan previamente o en cascada según el esquema.
     */
    public boolean eliminar(Connection conn, long reservaId) {
        String sql = "DELETE FROM reserva WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, reservaId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Error al eliminar reserva id=" + reservaId, e);
        }
    }

    private Optional<Reserva> buscarUnica(Connection conn, String sql, long id) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al consultar reserva id=" + id, e);
        }
    }

    private static Reserva mapRow(ResultSet rs) throws SQLException {
        Timestamp creadoEn = rs.getTimestamp("creado_en");
        return new Reserva(
                rs.getLong("id"),
                rs.getLong("cancha_id"),
                rs.getLong("organizador_id"),
                rs.getDate("fecha").toLocalDate(),
                rs.getTime("hora_inicio").toLocalTime(),
                rs.getTime("hora_fin").toLocalTime(),
                rs.getBigDecimal("horas_duracion"),
                rs.getInt("cantidad_participantes"),
                rs.getBigDecimal("monto_total"),
                EstadoReserva.valueOf(rs.getString("estado")),
                rs.getString("observaciones"),
                creadoEn != null ? creadoEn.toLocalDateTime() : null
        );
    }
}
