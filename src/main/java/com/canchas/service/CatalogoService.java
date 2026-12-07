package com.canchas.service;

import com.canchas.config.DatabaseConfig;
import com.canchas.model.Cancha;
import com.canchas.model.Deporte;
import com.canchas.model.Usuario;
import com.canchas.repository.CanchaRepository;
import com.canchas.repository.DataAccessException;
import com.canchas.repository.DeporteRepository;
import com.canchas.repository.UsuarioRepository;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Servicio de consulta y registro para el catálogo de deportes, canchas y usuarios.
 */
public class CatalogoService {

    private final DatabaseConfig databaseConfig;
    private final DeporteRepository deporteRepository;
    private final CanchaRepository canchaRepository;
    private final UsuarioRepository usuarioRepository;

    public CatalogoService(DatabaseConfig databaseConfig,
                           DeporteRepository deporteRepository,
                           CanchaRepository canchaRepository,
                           UsuarioRepository usuarioRepository) {
        this.databaseConfig = Objects.requireNonNull(databaseConfig, "databaseConfig es obligatorio");
        this.deporteRepository = Objects.requireNonNull(deporteRepository, "deporteRepository es obligatorio");
        this.canchaRepository = Objects.requireNonNull(canchaRepository, "canchaRepository es obligatorio");
        this.usuarioRepository = Objects.requireNonNull(usuarioRepository, "usuarioRepository es obligatorio");
    }

    public List<Deporte> listarDeportesActivos() {
        return deporteRepository.listarActivos();
    }

    public Optional<Deporte> buscarDeportePorId(long deporteId) {
        return deporteRepository.buscarPorId(deporteId);
    }

    public List<Cancha> listarCanchasDisponibles() {
        return canchaRepository.listarActivas();
    }

    public List<Cancha> listarCanchasDisponiblesPorDeporte(long deporteId) {
        return canchaRepository.listarActivasPorDeporte(deporteId);
    }

    public List<Cancha> listarTodasLasCanchas() {
        return canchaRepository.listarTodas();
    }

    public Optional<Cancha> buscarCanchaPorId(long canchaId) {
        return canchaRepository.buscarPorId(canchaId);
    }

    public List<Usuario> listarUsuariosActivos() {
        return usuarioRepository.listarActivos();
    }

    public Optional<Usuario> buscarUsuarioPorId(long usuarioId) {
        return usuarioRepository.buscarPorId(usuarioId);
    }

    public Optional<Usuario> buscarUsuarioPorDocumento(String documento) {
        return usuarioRepository.buscarPorDocumento(documento);
    }

    /**
     * Registra un nuevo usuario validando campos obligatorios y unicidad de correo/documento.
     *
     * @param nombreCompleto nombre completo del usuario
     * @param email          correo electrónico único
     * @param telefono       teléfono opcional
     * @param documento      documento de identidad único
     * @return usuario creado con su ID generado
     */
    public Usuario registrarUsuario(String nombreCompleto, String email, String telefono, String documento) {
        if (nombreCompleto == null || nombreCompleto.isBlank()) {
            throw new BusinessException("El nombre completo del usuario es obligatorio");
        }
        if (email == null || email.isBlank() || !email.contains("@")) {
            throw new BusinessException("Debe ingresar un correo electrónico válido");
        }
        if (documento == null || documento.isBlank()) {
            throw new BusinessException("El documento de identidad es obligatorio");
        }

        Usuario nuevo = new Usuario();
        nuevo.setNombreCompleto(nombreCompleto.trim());
        nuevo.setEmail(email.trim().toLowerCase());
        nuevo.setTelefono(telefono != null && !telefono.isBlank() ? telefono.trim() : null);
        nuevo.setDocumento(documento.trim());
        nuevo.setActivo(true);

        try {
            return usuarioRepository.crear(nuevo);
        } catch (DataAccessException e) {
            if (e.isUniqueViolation()) {
                throw new BusinessException("Ya existe un usuario registrado con ese correo o documento", e);
            }
            throw e;
        }
    }

    /**
     * Elimina definitivamente un usuario verificando antes que no tenga reservas
     * como organizador ni cuotas como participante. Toda la operación es transaccional
     * y, si existe una referencia, se informa con una excepción de negocio en español.
     *
     * @param usuarioId identificador del usuario a eliminar
     * @return usuario eliminado
     */
    public Usuario eliminarUsuario(long usuarioId) {
        try {
            return databaseConfig.executeInTransaction(conn -> {
                Usuario usuario = usuarioRepository.buscarPorId(conn, usuarioId)
                        .orElseThrow(() -> new BusinessException("No existe el usuario con id=" + usuarioId));

                long reservas = usuarioRepository.contarReservasComoOrganizador(conn, usuarioId);
                long cuotas = usuarioRepository.contarCuotasComoParticipante(conn, usuarioId);
                if (reservas > 0 || cuotas > 0) {
                    throw new BusinessException(
                            ("No se puede eliminar a «%s»: tiene %d reserva(s) como organizador y "
                                    + "%d cuota(s) como participante. Cancele o elimine esas reservas antes de borrar el usuario.")
                                    .formatted(usuario.getNombreCompleto(), reservas, cuotas));
                }

                if (!usuarioRepository.eliminar(conn, usuarioId)) {
                    throw new BusinessException("No fue posible eliminar el usuario id=" + usuarioId);
                }
                return usuario;
            });
        } catch (SQLException e) {
            throw new DataAccessException("Error transaccional al eliminar usuario id=" + usuarioId, e);
        } catch (DataAccessException e) {
            if (e.isForeignKeyViolation()) {
                throw new BusinessException(
                        "No se puede eliminar el usuario porque tiene reservas o cuotas asociadas.", e);
            }
            throw e;
        }
    }
}
