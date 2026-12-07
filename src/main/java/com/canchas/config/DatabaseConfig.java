package com.canchas.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;

/**
 * Configuración centralizada de conexión a PostgreSQL mediante JDBC.
 *
 * <p>La configuración se resuelve con esta prioridad:
 * <ol>
 *     <li>Propiedades del sistema ({@code -Ddb.host=...}, {@code -Ddb.password=...}).</li>
 *     <li>Variables de entorno {@code DB_*}.</li>
 *     <li>Archivo local {@code db.properties} (en el directorio de trabajo o en
 *         {@code ~/.canchas/db.properties}).</li>
 *     <li>Variables estándar de PostgreSQL {@code PG*}, por compatibilidad.</li>
 *     <li>Valores por defecto de desarrollo.</li>
 * </ol>
 *
 * <p>Variables de entorno soportadas: {@code DB_URL}, {@code DB_HOST}, {@code DB_PORT},
 * {@code DB_NAME}, {@code DB_USER}, {@code DB_PASSWORD}; también se aceptan
 * {@code PGHOST}, {@code PGPORT}, {@code PGDATABASE}, {@code PGUSER} y {@code PGPASSWORD}.
 */
public class DatabaseConfig {

    /**
     * Unidad de trabajo JDBC que recibe una conexión administrada.
     *
     * @param <T> tipo del resultado retornado por la operación
     */
    @FunctionalInterface
    public interface SqlWork<T> {
        T execute(Connection connection) throws SQLException;
    }

    public static final String DEFAULT_HOST = "localhost";
    public static final String DEFAULT_PORT = "5432";
    public static final String DEFAULT_DB_NAME = "canchas_db";
    public static final String DEFAULT_USER = "postgres";
    public static final String DEFAULT_PASSWORD = "postgres";

    /** Nombre del archivo local de credenciales que crea la GUI al configurar la conexión. */
    public static final String CONFIG_FILE_NAME = "db.properties";

    private final String url;
    private final String user;
    private final String password;

    public DatabaseConfig(String url, String user, String password) {
        this.url = requireNonBlank(url, "La URL JDBC no puede ser nula ni vacía");
        this.user = requireNonBlank(user, "El usuario de base de datos no puede ser nulo ni vacío");
        this.password = Objects.requireNonNull(password, "La contraseña de base de datos no puede ser nula");
    }

    /**
     * Construye una instancia leyendo propiedades del sistema, variables de entorno,
     * un archivo local {@code db.properties} y, por último, valores por defecto locales.
     *
     * @return configuración lista para abrir conexiones JDBC
     */
    public static DatabaseConfig fromEnvironment() {
        Properties archivo = cargarArchivoConfiguracion();

        String explicitUrl = primerValor(
                System.getProperty("db.url"),
                System.getenv("DB_URL"),
                archivo.getProperty("db.url"));
        String host = primerValor(
                System.getProperty("db.host"),
                System.getenv("DB_HOST"),
                archivo.getProperty("db.host"),
                System.getenv("PGHOST"),
                DEFAULT_HOST);
        String port = primerValor(
                System.getProperty("db.port"),
                System.getenv("DB_PORT"),
                archivo.getProperty("db.port"),
                System.getenv("PGPORT"),
                DEFAULT_PORT);
        String dbName = primerValor(
                System.getProperty("db.name"),
                System.getenv("DB_NAME"),
                archivo.getProperty("db.name"),
                System.getenv("PGDATABASE"),
                DEFAULT_DB_NAME);
        String user = primerValor(
                System.getProperty("db.user"),
                System.getenv("DB_USER"),
                archivo.getProperty("db.user"),
                System.getenv("PGUSER"),
                DEFAULT_USER);
        String password = primerValorPermitiendoVacio(
                System.getProperty("db.password"),
                System.getenv("DB_PASSWORD"),
                archivo.getProperty("db.password"),
                System.getenv("PGPASSWORD"),
                DEFAULT_PASSWORD);

        String jdbcUrl = (explicitUrl != null)
                ? explicitUrl
                : String.format("jdbc:postgresql://%s:%s/%s", host, port, dbName);

        return new DatabaseConfig(jdbcUrl, user, password);
    }

    private static Properties cargarArchivoConfiguracion() {
        Properties props = new Properties();
        Path ruta = rutaArchivoConfiguracion();
        if (ruta == null) {
            return props;
        }
        try (InputStream in = Files.newInputStream(ruta)) {
            props.load(in);
        } catch (IOException ignored) {
            // Si el archivo no puede leerse se continúa con variables y valores por defecto.
        }
        return props;
    }

    private static Path rutaArchivoConfiguracion() {
        String rutaExplicita = primerValor(System.getProperty("db.config"), System.getenv("DB_CONFIG"));
        if (rutaExplicita != null) {
            Path ruta = Path.of(rutaExplicita);
            return Files.isRegularFile(ruta) ? ruta : null;
        }
        Path local = Path.of(System.getProperty("user.dir", "."), CONFIG_FILE_NAME);
        if (Files.isRegularFile(local)) {
            return local;
        }
        Path usuario = Path.of(System.getProperty("user.home", "."), ".canchas", CONFIG_FILE_NAME);
        return Files.isRegularFile(usuario) ? usuario : null;
    }

    private static String primerValor(String... valores) {
        for (String valor : valores) {
            if (valor != null && !valor.isBlank()) {
                return valor.trim();
            }
        }
        return null;
    }

    private static String primerValorPermitiendoVacio(String... valores) {
        for (String valor : valores) {
            if (valor != null) {
                return valor;
            }
        }
        return null;
    }

    /**
     * Abre una nueva conexión JDBC a PostgreSQL usando la configuración actual.
     *
     * @return conexión activa a PostgreSQL
     * @throws SQLException si falla la conexión o la autenticación
     */
    public Connection getConnection() throws SQLException {
        return getConnection(10);
    }

    private Connection getConnection(int timeoutSegundos) throws SQLException {
        Properties propiedades = new Properties();
        propiedades.setProperty("user", user);
        propiedades.setProperty("password", password);
        if (timeoutSegundos > 0) {
            propiedades.setProperty("connectTimeout", String.valueOf(timeoutSegundos));
            propiedades.setProperty("loginTimeout", String.valueOf(timeoutSegundos));
        }
        return DriverManager.getConnection(url, propiedades);
    }

    /**
     * Ejecuta una operación de solo lectura o consulta con una conexión administrada.
     *
     * @param work lógica a ejecutar con la conexión abierta
     * @param <T>  tipo de retorno
     * @return resultado de la operación
     * @throws SQLException si ocurre un error JDBC
     */
    public <T> T executeWithConnection(SqlWork<T> work) throws SQLException {
        Objects.requireNonNull(work, "El bloque JDBC no puede ser nulo");
        try (Connection conn = getConnection()) {
            return work.execute(conn);
        }
    }

    /**
     * Ejecuta una operación dentro de una transacción JDBC explícita.
     * Realiza {@code commit} si finaliza sin excepciones y {@code rollback} automático en caso de fallo.
     *
     * @param work lógica transaccional a ejecutar
     * @param <T>  tipo de retorno
     * @return resultado retornado por {@code work}
     * @throws SQLException si ocurre un error de base de datos al iniciar, confirmar o revertir
     */
    public <T> T executeInTransaction(SqlWork<T> work) throws SQLException {
        Objects.requireNonNull(work, "El bloque transaccional no puede ser nulo");
        try (Connection conn = getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                T result = work.execute(conn);
                conn.commit();
                return result;
            } catch (Throwable ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                if (ex instanceof SQLException sqlEx) {
                    throw sqlEx;
                }
                if (ex instanceof RuntimeException runtimeEx) {
                    throw runtimeEx;
                }
                if (ex instanceof Error err) {
                    throw err;
                }
                throw new SQLException("Error inesperado durante la transacción", ex);
            } finally {
                try {
                    conn.setAutoCommit(previousAutoCommit);
                } catch (SQLException ignored) {
                    // La conexión está por cerrarse en el bloque try-with-resources.
                }
            }
        }
    }

    /**
     * Verifica si la conexión a PostgreSQL es válida dentro de un tiempo límite en segundos.
     *
     * @param timeoutSeconds segundos de espera máxima para validar la conexión
     * @return {@code true} si la conexión responde correctamente
     */
    public boolean testConnection(int timeoutSeconds) {
        return diagnosticarConexion(timeoutSeconds).isEmpty();
    }

    /**
     * Intenta conectar y, si falla, devuelve un diagnóstico legible con el mensaje JDBC,
     * el SQLState y una pista para corregir la configuración local.
     *
     * @param timeoutSeconds segundos de espera máxima para validar la conexión
     * @return diagnóstico del error o {@link Optional#empty()} si la conexión fue exitosa
     */
    public Optional<String> diagnosticarConexion(int timeoutSeconds) {
        try (Connection conn = getConnection(timeoutSeconds)) {
            return Optional.empty();
        } catch (SQLException e) {
            return Optional.of(describirErrorConexion(e));
        }
    }

    private static String describirErrorConexion(SQLException e) {
        String estado = e.getSQLState();
        String mensaje = e.getMessage() == null ? "Error JDBC al conectar" : e.getMessage();
        String pista = switch (estado == null ? "" : estado) {
            case "28P01", "28000" -> "usuario o contraseña incorrectos; configure sus credenciales en db.properties.";
            case "3D000" -> "la base de datos indicada no existe; ejecute sql/schema_y_seed.sql o créela.";
            case "08001", "08006" -> "no se pudo abrir la conexión; verifique el servicio y el puerto de PostgreSQL.";
            case "42501" -> "el usuario no tiene permisos suficientes sobre la base de datos.";
            default -> null;
        };
        return mensaje
                + (pista == null ? "" : " — " + pista)
                + " (SQLState " + (estado == null ? "desconocido" : estado) + ")";
    }

    public String getUrl() {
        return url;
    }

    public String getUser() {
        return user;
    }

    private static String requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    @Override
    public String toString() {
        return "DatabaseConfig{url='%s', user='%s'}".formatted(url, user);
    }
}
