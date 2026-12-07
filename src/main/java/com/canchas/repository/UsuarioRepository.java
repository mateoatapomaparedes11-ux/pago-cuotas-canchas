package com.canchas.repository;

import com.canchas.config.DatabaseConfig;
import com.canchas.model.Usuario;

import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Repositorio JDBC para gestionar usuarios (organizadores y participantes).
 */
public class UsuarioRepository {

    private static final String SELECT_BASE = """
            SELECT id, nombre_completo, email, telefono, documento, activo, creado_en
            FROM usuario
            """;

    private final DatabaseConfig databaseConfig;

    public UsuarioRepository(DatabaseConfig databaseConfig) {
        this.databaseConfig = Objects.requireNonNull(databaseConfig, "databaseConfig es obligatorio");
    }

    protected UsuarioRepository() {
        this.databaseConfig = null;
    }

    public Optional<Usuario> buscarPorId(long id) {
        try {
            return databaseConfig.executeWithConnection(conn -> buscarPorId(conn, id));
        } catch (SQLException e) {
            throw new DataAccessException("Error al buscar usuario por id=" + id, e);
        }
    }

    public Optional<Usuario> buscarPorId(Connection conn, long id) {
        String sql = SELECT_BASE + " WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al consultar usuario por id=" + id, e);
        }
    }

    public List<Usuario> buscarPorIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        try {
            return databaseConfig.executeWithConnection(conn -> buscarPorIds(conn, ids));
        } catch (SQLException e) {
            throw new DataAccessException("Error al buscar usuarios por lista de IDs", e);
        }
    }

    public List<Usuario> buscarPorIds(Connection conn, Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        String sql = SELECT_BASE + " WHERE id = ANY(?) ORDER BY id";
        Array sqlArray = null;
        try {
            sqlArray = conn.createArrayOf("bigint", ids.toArray(Long[]::new));
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setArray(1, sqlArray);
                List<Usuario> usuarios = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        usuarios.add(mapRow(rs));
                    }
                }
                return usuarios;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error al consultar usuarios por IDs", e);
        } finally {
            if (sqlArray != null) {
                try {
                    sqlArray.free();
                } catch (SQLException ignored) {
                }
            }
        }
    }

    public Optional<Usuario> buscarPorEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        String sql = SELECT_BASE + " WHERE LOWER(email) = LOWER(?)";
        try {
            return databaseConfig.executeWithConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, email.trim());
                    try (ResultSet rs = ps.executeQuery()) {
                        return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                    }
                }
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error al buscar usuario por email", e);
        }
    }

    public Optional<Usuario> buscarPorDocumento(String documento) {
        if (documento == null || documento.isBlank()) {
            return Optional.empty();
        }
        String sql = SELECT_BASE + " WHERE documento = ?";
        try {
            return databaseConfig.executeWithConnection(conn -> {
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, documento.trim());
                    try (ResultSet rs = ps.executeQuery()) {
                        return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
                    }
                }
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error al buscar usuario por documento", e);
        }
    }

    public List<Usuario> listarActivos() {
        String sql = SELECT_BASE + " WHERE activo = TRUE ORDER BY id";
        try {
            return databaseConfig.executeWithConnection(conn -> {
                List<Usuario> usuarios = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(sql);
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        usuarios.add(mapRow(rs));
                    }
                }
                return usuarios;
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error al listar usuarios activos", e);
        }
    }

    public Usuario crear(Usuario usuario) {
        Objects.requireNonNull(usuario, "usuario es obligatorio");
        try {
            return databaseConfig.executeWithConnection(conn -> crear(conn, usuario));
        } catch (SQLException e) {
            throw new DataAccessException("Error al crear usuario", e);
        }
    }

    public Usuario crear(Connection conn, Usuario usuario) {
        String sql = """
                INSERT INTO usuario (nombre_completo, email, telefono, documento, activo)
                VALUES (?, ?, ?, ?, ?)
                RETURNING id, creado_en
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, usuario.getNombreCompleto());
            ps.setString(2, usuario.getEmail());
            if (usuario.getTelefono() == null || usuario.getTelefono().isBlank()) {
                ps.setNull(3, Types.VARCHAR);
            } else {
                ps.setString(3, usuario.getTelefono().trim());
            }
            ps.setString(4, usuario.getDocumento());
            ps.setBoolean(5, usuario.isActivo());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    usuario.setId(rs.getLong("id"));
                    Timestamp creadoEn = rs.getTimestamp("creado_en");
                    usuario.setCreadoEn(creadoEn != null ? creadoEn.toLocalDateTime() : null);
                }
            }
            return usuario;
        } catch (SQLException e) {
            throw new DataAccessException("Error al insertar usuario en base de datos", e);
        }
    }

    /**
     * Cuenta las reservas en las que el usuario figura como organizador.
     */
    public long contarReservasComoOrganizador(Connection conn, long usuarioId) {
        return contar(conn, "SELECT COUNT(*) FROM reserva WHERE organizador_id = ?", usuarioId,
                "Error al contar reservas del organizador id=" + usuarioId);
    }

    /**
     * Cuenta las cuotas en las que el usuario figura como participante.
     */
    public long contarCuotasComoParticipante(Connection conn, long usuarioId) {
        return contar(conn, "SELECT COUNT(*) FROM cuota_pago WHERE participante_id = ?", usuarioId,
                "Error al contar cuotas del participante id=" + usuarioId);
    }

    /**
     * Elimina definitivamente un usuario dentro de una transacción activa.
     */
    public boolean eliminar(Connection conn, long usuarioId) {
        String sql = "DELETE FROM usuario WHERE id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, usuarioId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Error al eliminar usuario id=" + usuarioId, e);
        }
    }

    private static long contar(Connection conn, String sql, long usuarioId, String mensajeError) {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, usuarioId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw new DataAccessException(mensajeError, e);
        }
    }

    private static Usuario mapRow(ResultSet rs) throws SQLException {
        Timestamp creadoEn = rs.getTimestamp("creado_en");
        return new Usuario(
                rs.getLong("id"),
                rs.getString("nombre_completo"),
                rs.getString("email"),
                rs.getString("telefono"),
                rs.getString("documento"),
                rs.getBoolean("activo"),
                creadoEn != null ? creadoEn.toLocalDateTime() : null
        );
    }
}
