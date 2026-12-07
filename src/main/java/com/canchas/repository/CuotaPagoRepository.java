package com.canchas.repository;

import com.canchas.config.DatabaseConfig;
import com.canchas.model.CuotaPago;
import com.canchas.model.EstadoCuota;
import com.canchas.model.MedioPago;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Repositorio JDBC para la gestión de cuotas individuales y registro de pagos por participante.
 */
public class CuotaPagoRepository {

    private static final String SELECT_BASE = """
            SELECT id, reserva_id, participante_id, monto_cuota, estado,
                   fecha_pago, medio_pago, numero_operacion, creado_en
            FROM cuota_pago
            """;

    private final DatabaseConfig databaseConfig;

    public CuotaPagoRepository(DatabaseConfig databaseConfig) {
        this.databaseConfig = Objects.requireNonNull(databaseConfig, "databaseConfig es obligatorio");
    }

    protected CuotaPagoRepository() {
        this.databaseConfig = null;
    }

    public List<CuotaPago> insertarTodas(List<CuotaPago> cuotas) {
        if (cuotas == null || cuotas.isEmpty()) {
            return Collections.emptyList();
        }
        try {
            return databaseConfig.executeInTransaction(conn -> insertarTodas(conn, cuotas));
        } catch (SQLException e) {
            throw new DataAccessException("Error al insertar cuotas de reserva", e);
        }
    }

    public List<CuotaPago> insertarTodas(Connection conn, List<CuotaPago> cuotas) {
        if (cuotas == null || cuotas.isEmpty()) {
            return Collections.emptyList();
        }
        String sql = """
                INSERT INTO cuota_pago (
                    reserva_id, participante_id, monto_cuota, estado,
                    fecha_pago, medio_pago, numero_operacion
                )
                VALUES (?, ?, ?, ?, ?, ?, ?)
                RETURNING id, creado_en
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (CuotaPago cuota : cuotas) {
                ps.setLong(1, cuota.getReservaId());
                ps.setLong(2, cuota.getParticipanteId());
                ps.setBigDecimal(3, cuota.getMontoCuota());
                ps.setString(4, cuota.getEstado().name());
                if (cuota.getFechaPago() != null) {
                    ps.setTimestamp(5, Timestamp.valueOf(cuota.getFechaPago()));
                } else {
                    ps.setNull(5, Types.TIMESTAMP);
                }
                if (cuota.getMedioPago() != null) {
                    ps.setString(6, cuota.getMedioPago().name());
                } else {
                    ps.setNull(6, Types.VARCHAR);
                }
                if (cuota.getNumeroOperacion() != null && !cuota.getNumeroOperacion().isBlank()) {
                    ps.setString(7, cuota.getNumeroOperacion().trim());
                } else {
                    ps.setNull(7, Types.VARCHAR);
                }

                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        cuota.setId(rs.getLong("id"));
                        Timestamp creadoEn = rs.getTimestamp("creado_en");
                        cuota.setCreadoEn(creadoEn != null ? creadoEn.toLocalDateTime() : null);
                    }
                }
            }
            return cuotas;
        } catch (SQLException e) {
            throw new DataAccessException("Error al insertar cuotas por participante", e);
        }
    }

    public Optional<CuotaPago> buscarPorId(long cuotaId) {
        try {
            return databaseConfig.executeWithConnection(conn -> buscarPorId(conn, cuotaId));
        } catch (SQLException e) {
            throw new DataAccessException("Error al buscar cuota id=" + cuotaId, e);
        }
    }

    public Optional<CuotaPago> buscarPorId(Connection conn, long cuotaId) {
        String sql = SELECT_BASE + " WHERE id = ?";
        return buscarUnicaPorId(conn, sql, cuotaId);
    }

    public Optional<CuotaPago> buscarPorIdParaActualizar(Connection conn, long cuotaId) {
        String sql = SELECT_BASE + " WHERE id = ? FOR UPDATE";
        return buscarUnicaPorId(conn, sql, cuotaId);
    }

    public Optional<CuotaPago> buscarPorReservaYParticipante(long reservaId, long participanteId) {
        try {
            return databaseConfig.executeWithConnection(
                    conn -> buscarPorReservaYParticipante(conn, reservaId, participanteId));
        } catch (SQLException e) {
            throw new DataAccessException("Error al buscar cuota por reserva y participante", e);
        }
    }

    public Optional<CuotaPago> buscarPorReservaYParticipante(Connection conn, long reservaId, long participanteId) {
        String sql = SELECT_BASE + " WHERE reserva_id = ? AND participante_id = ?";
        return buscarPorReservaYParticipanteSql(conn, sql, reservaId, participanteId);
    }

    public Optional<CuotaPago> buscarPorReservaYParticipanteParaActualizar(Connection conn, long reservaId, long participanteId) {
        String sql = SELECT_BASE + " WHERE reserva_id = ? AND participante_id = ? FOR UPDATE";
        return buscarPorReservaYParticipanteSql(conn, sql, reservaId, participanteId);
    }

    public List<CuotaPago> listarPorReserva(long reservaId) {
        try {
            return databaseConfig.executeWithConnection(conn -> listarPorReserva(conn, reservaId));
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar cuotas de la reserva id=" + reservaId, e);
        }
    }

    public List<CuotaPago> listarPorReserva(Connection conn, long reservaId) {
        String sql = SELECT_BASE + " WHERE reserva_id = ? ORDER BY id";
        List<CuotaPago> cuotas = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, reservaId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    cuotas.add(mapRow(rs));
                }
            }
            return cuotas;
        } catch (SQLException e) {
            throw new DataAccessException("Error al consultar cuotas de la reserva id=" + reservaId, e);
        }
    }

    public boolean registrarPago(long cuotaId, LocalDateTime fechaPago, MedioPago medioPago, String numeroOperacion) {
        try {
            return databaseConfig.executeWithConnection(
                    conn -> registrarPago(conn, cuotaId, fechaPago, medioPago, numeroOperacion));
        } catch (SQLException e) {
            throw new DataAccessException("Error al registrar pago de cuota id=" + cuotaId, e);
        }
    }

    public boolean registrarPago(Connection conn, long cuotaId, LocalDateTime fechaPago,
                                 MedioPago medioPago, String numeroOperacion) {
        String sql = """
                UPDATE cuota_pago
                SET estado = 'PAGADO',
                    fecha_pago = ?,
                    medio_pago = ?,
                    numero_operacion = ?
                WHERE id = ?
                  AND estado = 'PENDIENTE'
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(fechaPago));
            ps.setString(2, medioPago.name());
            if (numeroOperacion == null || numeroOperacion.isBlank()) {
                ps.setNull(3, Types.VARCHAR);
            } else {
                ps.setString(3, numeroOperacion.trim());
            }
            ps.setLong(4, cuotaId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Error al actualizar pago de cuota id=" + cuotaId, e);
        }
    }

    public long contarPendientesPorReserva(long reservaId) {
        try {
            return databaseConfig.executeWithConnection(conn -> contarPendientesPorReserva(conn, reservaId));
        } catch (SQLException e) {
            throw new DataAccessException("Error al contar cuotas pendientes de reserva id=" + reservaId, e);
        }
    }

    public long contarPendientesPorReserva(Connection conn, long reservaId) {
        String sql = "SELECT COUNT(*) FROM cuota_pago WHERE reserva_id = ? AND estado = 'PENDIENTE'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, reservaId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al contar cuotas pendientes de reserva id=" + reservaId, e);
        }
    }

    /**
     * Cuenta las cuotas ya pagadas de una reserva (recaudación registrada).
     */
    public long contarPagadasPorReserva(Connection conn, long reservaId) {
        String sql = "SELECT COUNT(*) FROM cuota_pago WHERE reserva_id = ? AND estado = 'PAGADO'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, reservaId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al contar cuotas pagadas de reserva id=" + reservaId, e);
        }
    }

    /**
     * Elimina todas las cuotas de una reserva dentro de una transacción activa.
     *
     * @return cantidad de cuotas eliminadas
     */
    public int eliminarPorReserva(Connection conn, long reservaId) {
        String sql = "DELETE FROM cuota_pago WHERE reserva_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, reservaId);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Error al eliminar cuotas de la reserva id=" + reservaId, e);
        }
    }

    private Optional<CuotaPago> buscarUnicaPorId(Connection conn, String sql, long cuotaId) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, cuotaId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al consultar cuota id=" + cuotaId, e);
        }
    }

    private Optional<CuotaPago> buscarPorReservaYParticipanteSql(Connection conn, String sql,
                                                                 long reservaId, long participanteId) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, reservaId);
            ps.setLong(2, participanteId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al consultar cuota de participante", e);
        }
    }

    private static CuotaPago mapRow(ResultSet rs) throws SQLException {
        Timestamp fechaPago = rs.getTimestamp("fecha_pago");
        String medioPagoStr = rs.getString("medio_pago");
        Timestamp creadoEn = rs.getTimestamp("creado_en");

        return new CuotaPago(
                rs.getLong("id"),
                rs.getLong("reserva_id"),
                rs.getLong("participante_id"),
                rs.getBigDecimal("monto_cuota"),
                EstadoCuota.valueOf(rs.getString("estado")),
                fechaPago != null ? fechaPago.toLocalDateTime() : null,
                medioPagoStr != null ? MedioPago.valueOf(medioPagoStr) : null,
                rs.getString("numero_operacion"),
                creadoEn != null ? creadoEn.toLocalDateTime() : null
        );
    }
}
