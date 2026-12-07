package com.canchas.repository;

import com.canchas.config.DatabaseConfig;
import com.canchas.model.Cancha;
import com.canchas.model.EstadoCancha;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Repositorio JDBC para consultar canchas deportivas.
 */
public class CanchaRepository {

    private static final String SELECT_BASE = """
            SELECT id, deporte_id, nombre, ubicacion, estado, creado_en
            FROM cancha
            """;

    private final DatabaseConfig databaseConfig;

    public CanchaRepository(DatabaseConfig databaseConfig) {
        this.databaseConfig = Objects.requireNonNull(databaseConfig, "databaseConfig es obligatorio");
    }

    protected CanchaRepository() {
        this.databaseConfig = null;
    }

    public Optional<Cancha> buscarPorId(long id) {
        try {
            return databaseConfig.executeWithConnection(conn -> buscarPorId(conn, id));
        } catch (SQLException e) {
            throw new DataAccessException("Error al buscar cancha por id=" + id, e);
        }
    }

    public Optional<Cancha> buscarPorId(Connection conn, long id) {
        String sql = SELECT_BASE + " WHERE id = ?";
        return buscarUnica(conn, sql, id);
    }

    /**
     * Obtiene y bloquea la fila de la cancha durante una transacción ({@code FOR UPDATE})
     * para serializar reservas concurrentes sobre la misma cancha.
     */
    public Optional<Cancha> buscarPorIdParaActualizar(Connection conn, long id) {
        String sql = SELECT_BASE + " WHERE id = ? FOR UPDATE";
        return buscarUnica(conn, sql, id);
    }

    public List<Cancha> listarActivas() {
        String sql = SELECT_BASE + " WHERE estado = 'DISPONIBLE' ORDER BY deporte_id, id";
        try {
            return databaseConfig.executeWithConnection(conn -> listarPorConsulta(conn, sql));
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar canchas disponibles", e);
        }
    }

    public List<Cancha> listarActivasPorDeporte(long deporteId) {
        String sql = SELECT_BASE + " WHERE deporte_id = ? AND estado = 'DISPONIBLE' ORDER BY id";
        try {
            return databaseConfig.executeWithConnection(conn -> {
                List<Cancha> resultado = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, deporteId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            resultado.add(mapRow(rs));
                        }
                    }
                }
                return resultado;
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar canchas activas por deporteId=" + deporteId, e);
        }
    }

    public List<Cancha> listarPorDeporte(long deporteId) {
        String sql = SELECT_BASE + " WHERE deporte_id = ? ORDER BY id";
        try {
            return databaseConfig.executeWithConnection(conn -> {
                List<Cancha> resultado = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setLong(1, deporteId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            resultado.add(mapRow(rs));
                        }
                    }
                }
                return resultado;
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar canchas por deporteId=" + deporteId, e);
        }
    }

    public List<Cancha> listarTodas() {
        String sql = SELECT_BASE + " ORDER BY id";
        try {
            return databaseConfig.executeWithConnection(conn -> listarPorConsulta(conn, sql));
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar todas las canchas", e);
        }
    }

    private Optional<Cancha> buscarUnica(Connection conn, String sql, long id) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al consultar cancha por id=" + id, e);
        }
    }

    private List<Cancha> listarPorConsulta(Connection conn, String sql) throws SQLException {
        List<Cancha> resultado = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                resultado.add(mapRow(rs));
            }
        }
        return resultado;
    }

    private static Cancha mapRow(ResultSet rs) throws SQLException {
        Timestamp creadoEn = rs.getTimestamp("creado_en");
        return new Cancha(
                rs.getLong("id"),
                rs.getLong("deporte_id"),
                rs.getString("nombre"),
                rs.getString("ubicacion"),
                EstadoCancha.valueOf(rs.getString("estado")),
                creadoEn != null ? creadoEn.toLocalDateTime() : null
        );
    }
}
