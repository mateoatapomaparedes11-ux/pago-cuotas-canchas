package com.canchas.repository;

import java.sql.SQLException;

/**
 * Excepción no verificada para encapsular errores de acceso a datos JDBC/PostgreSQL.
 */
public class DataAccessException extends RuntimeException {

    private final String sqlState;

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
        this.sqlState = (cause instanceof SQLException sqlEx) ? sqlEx.getSQLState() : null;
    }

    public DataAccessException(String message) {
        super(message);
        this.sqlState = null;
    }

    /**
     * Código SQLSTATE reportado por PostgreSQL cuando la causa es una {@link SQLException}.
     *
     * @return código SQLSTATE (por ejemplo {@code 23505} para clave única duplicada) o {@code null}
     */
    public String getSqlState() {
        return sqlState;
    }

    public boolean isUniqueViolation() {
        return "23505".equals(sqlState);
    }

    public boolean isForeignKeyViolation() {
        return "23503".equals(sqlState);
    }
}
