package com.canchas.ui.gui;

import com.canchas.config.DatabaseConfig;
import com.canchas.repository.CanchaRepository;
import com.canchas.repository.CuotaPagoRepository;
import com.canchas.repository.DeporteRepository;
import com.canchas.repository.ReservaRepository;
import com.canchas.repository.UsuarioRepository;
import com.canchas.service.CatalogoService;
import com.canchas.service.CuotaPagoService;
import com.canchas.service.ReservaService;

/**
 * Contenedor de configuración y servicios de negocio compartidos por la interfaz gráfica.
 * La vista nunca ejecuta SQL: siempre delega en estos servicios y repositorios.
 */
public final class GuiServices {

    public final DatabaseConfig databaseConfig;
    public final CatalogoService catalogo;
    public final ReservaService reservas;
    public final CuotaPagoService cuotas;

    private GuiServices(DatabaseConfig databaseConfig, CatalogoService catalogo,
                        ReservaService reservas, CuotaPagoService cuotas) {
        this.databaseConfig = databaseConfig;
        this.catalogo = catalogo;
        this.reservas = reservas;
        this.cuotas = cuotas;
    }

    public static GuiServices create(DatabaseConfig config) {
        DeporteRepository deporteRepository = new DeporteRepository(config);
        CanchaRepository canchaRepository = new CanchaRepository(config);
        UsuarioRepository usuarioRepository = new UsuarioRepository(config);
        ReservaRepository reservaRepository = new ReservaRepository(config);
        CuotaPagoRepository cuotaPagoRepository = new CuotaPagoRepository(config);

        return new GuiServices(
                config,
                new CatalogoService(config, deporteRepository, canchaRepository, usuarioRepository),
                new ReservaService(config, deporteRepository, canchaRepository, usuarioRepository,
                        reservaRepository, cuotaPagoRepository),
                new CuotaPagoService(config, cuotaPagoRepository, reservaRepository, canchaRepository,
                        deporteRepository, usuarioRepository)
        );
    }
}
