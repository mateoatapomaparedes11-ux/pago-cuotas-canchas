package com.canchas.repository;

import com.canchas.config.DatabaseConfig;
import com.canchas.model.Deporte;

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
 * Repositorio JDBC para consultar deportes y sus reglas de tarifa y aforo desde PostgreSQL.
 */
public class DeporteRepository {

    private static final String SELECT_BASE = """
            SELECT id, nombre, tarifa_hora, min_participantes, max_participantes, activo, creado_en
            FROM deporte
            """;

    private final DatabaseConfig databaseConfig;

    public DeporteRepository(DatabaseConfig databaseConfig) {
        this.databaseConfig = Objects.requireNonNull(databaseConfig, "databaseConfig es obligatorio");
    }

    protected DeporteRepository() {
        this.databaseConfig = null;
    }

    public List<Deporte> listarActivos() {
        String sql = SELECT_BASE + " WHERE activo = TRUE ORDER BY id";
        try {
            return databaseConfig.executeWithConnection(conn -> listarPorConsulta(conn, sql));
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar deportes activos", e);
        }
    }

    public List<Deporte> listarTodos() {
        String sql = SELECT_BASE + " ORDER BY id";
        try {
            return databaseConfig.executeWithConnection(conn -> listarPorConsulta(conn, sql));
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar todos los deportes", e);
        }
    }

    public Optional<Deporte> buscarPorId(long id) {
        try {
            return databaseConfig.executeWithConnection(conn -> buscarPorId(conn, id));
        } catch (SQLException e) {
            throw new DataAccessException("Error al buscar deporte por id=" + id, e);
        }
    }

    public Optional<Deporte> buscarPorId(Connection conn, long id) {
        String sql = SELECT_BASE + " WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al consultar deporte por id=" + id, e);
        }
    }

    public Optional<Deporte> buscarPorNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            return Optional.empty();
        }
        String sql = SELECT_BASE + " WHERE LOWER(nombre) = LOWER(?)";
        try {
            return databaseConfig.executeWithConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, nombre.trim());
                    try (ResultSet rs = ps.executeQuery()) {
                        return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                    }
                }
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error al buscar deporte por nombre=" + nombre, e);
        }
    }

    private List<Deporte> listarPorConsulta(Connection conn, String sql) throws SQLException {
        List<Deporte> resultado = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                resultado.add(mapRow(rs));
            }
        }
        return resultado;
    }

    private static Deporte mapRow(ResultSet rs) throws SQLException {
        Timestamp creadoEn = rs.getTimestamp("creado_en");
        return new Deporte(
                rs.getLong("id"),
                rs.getString("nombre"),
                rs.getBigDecimal("tarifa_hora"),
                rs.getInt("min_participantes"),
                rs.getInt("max_participantes"),
                rs.getBoolean("activo"),
                creadoEn != null ? creadoEn.toLocalDateTime() : null
        );
    }
}
