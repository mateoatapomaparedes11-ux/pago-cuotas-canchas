package com.canchas.service;

import com.canchas.config.DatabaseConfig;
import com.canchas.model.Usuario;
import com.canchas.repository.CanchaRepository;
import com.canchas.repository.DeporteRepository;
import com.canchas.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogoServiceTest {

    private Usuario usuario;
    private long reservasComoOrganizador;
    private long cuotasComoParticipante;
    private boolean eliminado;
    private CatalogoService catalogoService;

    @BeforeEach
    void setUp() {
        usuario = new Usuario(7L, "Ana Torres", "ana@correo.com", "999111222", "72000007", true, null);
        reservasComoOrganizador = 0;
        cuotasComoParticipante = 0;
        eliminado = false;

        DatabaseConfig stubDb = new DatabaseConfig("jdbc:postgresql://localhost:5432/test", "u", "p") {
            @Override
            public <T> T executeInTransaction(SqlWork<T> work) throws java.sql.SQLException {
                return work.execute(null);
            }
        };

        UsuarioRepository usuarioRepo = new UsuarioRepository() {
            @Override
            public Optional<Usuario> buscarPorId(Connection conn, long id) {
                return id == 7L ? Optional.of(usuario) : Optional.empty();
            }

            @Override
            public long contarReservasComoOrganizador(Connection conn, long usuarioId) {
                return reservasComoOrganizador;
            }

            @Override
            public long contarCuotasComoParticipante(Connection conn, long usuarioId) {
                return cuotasComoParticipante;
            }

            @Override
            public boolean eliminar(Connection conn, long usuarioId) {
                eliminado = true;
                return true;
            }
        };

        catalogoService = new CatalogoService(stubDb,
                new DeporteRepository(stubDb),
                new CanchaRepository(stubDb),
                usuarioRepo);
    }

    @Test
    void eliminaUsuarioSinDependencias() {
        Usuario eliminadoUsuario = catalogoService.eliminarUsuario(7L);

        assertEquals(7L, eliminadoUsuario.getId());
        assertTrue(eliminado);
    }

    @Test
    void rechazaEliminarUsuarioConReservasComoOrganizador() {
        reservasComoOrganizador = 1;

        BusinessException error = assertThrows(BusinessException.class,
                () -> catalogoService.eliminarUsuario(7L));

        assertTrue(error.getMessage().contains("1 reserva"));
        assertFalse(eliminado);
    }

    @Test
    void rechazaEliminarUsuarioConCuotasComoParticipante() {
        cuotasComoParticipante = 3;

        BusinessException error = assertThrows(BusinessException.class,
                () -> catalogoService.eliminarUsuario(7L));

        assertTrue(error.getMessage().contains("3 cuota"));
        assertFalse(eliminado);
    }

    @Test
    void rechazaEliminarUsuarioInexistente() {
        assertThrows(BusinessException.class, () -> catalogoService.eliminarUsuario(99L));
        assertFalse(eliminado);
    }
}
