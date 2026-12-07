package com.canchas.ui.gui;

import com.canchas.config.DatabaseConfig;
import com.canchas.model.Usuario;
import com.canchas.repository.DataAccessException;
import com.canchas.service.BusinessException;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;

/**
 * Ventana principal de la interfaz gráfica de escritorio.
 *
 * <p>Navegación lateral con tres vistas conectadas a los servicios existentes:
 * nueva reserva, reservas/pagos y catálogo/disponibilidad. El organizador activo
 * se elige en la cabecera y puede registrarse al vuelo.
 */
public final class CanchasGuiApp extends JFrame implements GuiContext {

    private static final String[] TITULOS = {
            "Nueva reserva", "Reservas y pagos", "Catálogo y disponibilidad"};
    private static final String[] SUBTITULOS = {
            "Elija deporte, cancha y participantes para generar las cuotas.",
            "Consulte cuotas, registre pagos y controle la recaudación.",
            "Tarifas, canchas y verificación de horarios en PostgreSQL."};

    private final GuiServices services;

    private final DefaultComboBoxModel<Usuario> modeloOrganizadores = new DefaultComboBoxModel<>();
    private final JComboBox<Usuario> comboOrganizador = new JComboBox<>(modeloOrganizadores);
    private final JLabel lblTitulo = UiTheme.h1(TITULOS[0]);
    private final JLabel lblSubtitulo = UiTheme.muted(SUBTITULOS[0]);
    private final JLabel banner = new JLabel(" ");
    private final JPanel bannerHolder = new JPanel(new BorderLayout());
    private final JPanel cards = new JPanel(new CardLayout());
    private final List<UiTheme.NavButton> navButtons = new ArrayList<>();

    private JLabel lblEstadoDb;
    private Timer bannerTimer;
    private boolean actualizandoOrganizadores;
    private Usuario activeOrganizer;

    private ReservaFormPanel reservaFormPanel;
    private ReservasPanel reservasPanel;
    private CatalogoPanel catalogoPanel;
    private RefreshablePanel[] refrescables;

    public CanchasGuiApp(GuiServices services) {
        super("Canchas · Pago de cuotas para reservas");
        this.services = services;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1100, 720));
        setSize(1280, 820);
        setLocationRelativeTo(null);

        construirInterfaz();
        java.util.Optional<String> errorConexion = services.databaseConfig.diagnosticarConexion(4);
        actualizarEstadoConexion(errorConexion.isEmpty());
        refreshOrganizers(null);
        navegar(0);

        if (errorConexion.isPresent()) {
            mostrarBanner("No se pudo conectar a PostgreSQL: " + errorConexion.get()
                    + " La aplicación seguirá abierta; vuelva a abrirla para configurar la conexión.", true);
        }

        Thread.setDefaultUncaughtExceptionHandler((hilo, ex) -> {
            ex.printStackTrace();
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this,
                    "Ocurrió un error inesperado:\n" + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE));
        });
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // Se mantiene el look and feel por defecto si no está disponible.
        }
        UiTheme.installDefaults();

        DatabaseConfig config = DatabaseConfig.fromEnvironment();
        if (config.diagnosticarConexion(3).isPresent()) {
            config = ConexionDialog.configurar(config);
        }
        GuiServices guiServices = GuiServices.create(config);
        SwingUtilities.invokeLater(() -> new CanchasGuiApp(guiServices).setVisible(true));
    }

    // ========================================================================
    // CONSTRUCCIÓN DE LA VENTANA
    // ========================================================================
    private void construirInterfaz() {
        JPanel raiz = new JPanel(new BorderLayout());
        raiz.setBackground(UiTheme.BG);
        raiz.add(construirSidebar(), BorderLayout.WEST);

        JPanel principal = new JPanel(new BorderLayout());
        principal.setBackground(UiTheme.BG);
        principal.add(construirCabecera(), BorderLayout.NORTH);

        JPanel centro = new JPanel(new BorderLayout());
        centro.setBackground(UiTheme.BG);
        centro.add(construirBanner(), BorderLayout.NORTH);

        reservaFormPanel = new ReservaFormPanel(this);
        reservasPanel = new ReservasPanel(this);
        catalogoPanel = new CatalogoPanel(this);
        refrescables = new RefreshablePanel[]{reservaFormPanel, reservasPanel, catalogoPanel};

        cards.setOpaque(false);
        cards.setBorder(new EmptyBorder(6, 24, 24, 24));
        cards.add(reservaFormPanel, "0");
        cards.add(reservasPanel, "1");
        cards.add(catalogoPanel, "2");

        centro.add(cards, BorderLayout.CENTER);
        principal.add(centro, BorderLayout.CENTER);
        raiz.add(principal, BorderLayout.CENTER);
        setContentPane(raiz);
    }

    private JPanel construirSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(UiTheme.CARD);
        sidebar.setPreferredSize(new Dimension(232, 0));
        sidebar.setBorder(new MatteBorder(0, 0, 0, 1, UiTheme.BORDER));

        JPanel arriba = new JPanel();
        arriba.setLayout(new BoxLayout(arriba, BoxLayout.Y_AXIS));
        arriba.setOpaque(false);

        JPanel marca = new JPanel(new BorderLayout(12, 0));
        marca.setOpaque(false);
        marca.setBorder(new EmptyBorder(24, 20, 26, 20));
        marca.setAlignmentX(Component.LEFT_ALIGNMENT);

        UiTheme.Pill icono = new UiTheme.Pill("C", Color.WHITE, UiTheme.ACCENT);
        icono.setFont(new Font("Segoe UI", Font.BOLD, 18));
        icono.setPreferredSize(new Dimension(38, 38));

        JPanel textos = new JPanel();
        textos.setLayout(new BoxLayout(textos, BoxLayout.Y_AXIS));
        textos.setOpaque(false);
        JLabel nombre = new JLabel("Canchas");
        nombre.setFont(new Font("Segoe UI", Font.BOLD, 18));
        nombre.setForeground(UiTheme.TEXT);
        textos.add(nombre);
        textos.add(UiTheme.muted("Pago de cuotas"));

        marca.add(icono, BorderLayout.WEST);
        marca.add(textos, BorderLayout.CENTER);
        arriba.add(marca);

        JPanel nav = new JPanel();
        nav.setLayout(new BoxLayout(nav, BoxLayout.Y_AXIS));
        nav.setOpaque(false);
        nav.setBorder(new EmptyBorder(0, 12, 0, 12));
        nav.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (int i = 0; i < TITULOS.length; i++) {
            UiTheme.NavButton boton = new UiTheme.NavButton(TITULOS[i]);
            boton.setAlignmentX(Component.LEFT_ALIGNMENT);
            boton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            int indice = i;
            boton.addActionListener(e -> navegar(indice));
            nav.add(boton);
            nav.add(Box.createVerticalStrut(4));
            navButtons.add(boton);
        }
        arriba.add(nav);

        sidebar.add(arriba, BorderLayout.NORTH);
        sidebar.add(construirEstadoDb(), BorderLayout.SOUTH);
        return sidebar;
    }

    private JPanel construirEstadoDb() {
        JPanel abajo = new JPanel();
        abajo.setLayout(new BoxLayout(abajo, BoxLayout.Y_AXIS));
        abajo.setOpaque(false);
        abajo.setBorder(new EmptyBorder(16, 20, 22, 20));

        lblEstadoDb = new JLabel("●  Verificando conexión...");
        lblEstadoDb.setFont(UiTheme.SMALL_BOLD);
        lblEstadoDb.setForeground(UiTheme.MUTED);
        lblEstadoDb.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel motor = UiTheme.muted("PostgreSQL · base canchas_db");
        motor.setToolTipText(services.databaseConfig.getUrl());
        motor.setAlignmentX(Component.LEFT_ALIGNMENT);

        abajo.add(lblEstadoDb);
        abajo.add(Box.createVerticalStrut(6));
        abajo.add(motor);
        return abajo;
    }

    private JPanel construirCabecera() {
        JPanel cabecera = new JPanel(new BorderLayout(20, 0));
        cabecera.setBackground(UiTheme.BG);
        cabecera.setBorder(new EmptyBorder(20, 24, 10, 24));

        JPanel titulos = new JPanel();
        titulos.setLayout(new BoxLayout(titulos, BoxLayout.Y_AXIS));
        titulos.setOpaque(false);
        lblTitulo.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblSubtitulo.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblSubtitulo.setBorder(new EmptyBorder(4, 0, 0, 0));
        titulos.add(lblTitulo);
        titulos.add(lblSubtitulo);
        cabecera.add(titulos, BorderLayout.WEST);

        UiTheme.styleCombo(comboOrganizador);
        comboOrganizador.setRenderer(UiTheme.render((Usuario u) ->
                u == null ? "Sin usuarios registrados" : u.getNombreCompleto() + " · " + u.getDocumento()));
        comboOrganizador.setPreferredSize(new Dimension(250, 36));
        comboOrganizador.setMaximumSize(new Dimension(280, 36));
        comboOrganizador.addActionListener(e -> {
            if (actualizandoOrganizadores) {
                return;
            }
            Usuario seleccionado = (Usuario) comboOrganizador.getSelectedItem();
            activeOrganizer = seleccionado;
            if (reservaFormPanel != null) {
                reservaFormPanel.setOrganizador(seleccionado);
            }
        });

        UiTheme.RoundedButton btnNuevo = UiTheme.secondaryButton("+ Nuevo");
        btnNuevo.addActionListener(e -> registrarOrganizador());

        UiTheme.RoundedButton btnEliminar = UiTheme.secondaryButton("Eliminar");
        btnEliminar.setForeground(UiTheme.DANGER);
        btnEliminar.addActionListener(e -> eliminarOrganizador());

        JPanel fila = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        fila.setOpaque(false);
        fila.add(comboOrganizador);
        fila.add(btnNuevo);
        fila.add(btnEliminar);

        JPanel organizador = new JPanel();
        organizador.setLayout(new BoxLayout(organizador, BoxLayout.Y_AXIS));
        organizador.setOpaque(false);
        JLabel etiqueta = new JLabel("ORGANIZADOR ACTIVO");
        etiqueta.setFont(UiTheme.SMALL_BOLD);
        etiqueta.setForeground(UiTheme.MUTED);
        etiqueta.setAlignmentX(Component.LEFT_ALIGNMENT);
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);
        organizador.add(etiqueta);
        organizador.add(fila);

        cabecera.add(organizador, BorderLayout.EAST);
        return cabecera;
    }

    private JPanel construirBanner() {
        bannerHolder.setOpaque(false);
        bannerHolder.setBorder(new EmptyBorder(0, 24, 8, 24));
        banner.setOpaque(true);
        banner.setFont(UiTheme.SMALL_BOLD);
        banner.setBorder(new EmptyBorder(10, 16, 10, 16));
        bannerHolder.add(banner, BorderLayout.CENTER);
        bannerHolder.setVisible(false);
        return bannerHolder;
    }

    private void navegar(int indice) {
        CardLayout layout = (CardLayout) cards.getLayout();
        layout.show(cards, String.valueOf(indice));
        for (int i = 0; i < navButtons.size(); i++) {
            navButtons.get(i).setActivo(i == indice);
        }
        lblTitulo.setText(TITULOS[indice]);
        lblSubtitulo.setText(SUBTITULOS[indice]);
        try {
            refrescables[indice].onShown();
        } catch (RuntimeException e) {
            showError("No se pudo actualizar la vista: " + e.getMessage());
        }
    }

    // ========================================================================
    // GUI CONTEXT
    // ========================================================================
    @Override
    public GuiServices services() {
        return services;
    }

    @Override
    public Usuario activeOrganizer() {
        return activeOrganizer;
    }

    @Override
    public void refreshOrganizers(Usuario preferred) {
        try {
            List<Usuario> usuarios = services.catalogo.listarUsuariosActivos();
            Usuario objetivo = preferred != null ? preferred : activeOrganizer;

            actualizandoOrganizadores = true;
            modeloOrganizadores.removeAllElements();
            for (Usuario usuario : usuarios) {
                modeloOrganizadores.addElement(usuario);
            }
            Usuario seleccion = null;
            if (objetivo != null) {
                for (Usuario usuario : usuarios) {
                    if (usuario.getId().equals(objetivo.getId())) {
                        seleccion = usuario;
                        break;
                    }
                }
            }
            if (seleccion == null && !usuarios.isEmpty()) {
                seleccion = usuarios.get(0);
            }
            if (seleccion != null) {
                comboOrganizador.setSelectedItem(seleccion);
            }
            comboOrganizador.setEnabled(!usuarios.isEmpty());
            activeOrganizer = seleccion;
            if (reservaFormPanel != null) {
                reservaFormPanel.setOrganizador(seleccion);
            }
        } catch (DataAccessException e) {
            showError("No se pudieron cargar los organizadores: " + e.getMessage());
        } finally {
            actualizandoOrganizadores = false;
        }
    }

    @Override
    public void showSuccess(String mensaje) {
        mostrarBanner(mensaje, false);
    }

    @Override
    public void showError(String mensaje) {
        mostrarBanner(mensaje, true);
    }

    @Override
    public void reservationCreated(long reservaId) {
        navegar(1);
        reservasPanel.seleccionarReserva(reservaId);
        showSuccess("Reserva #" + reservaId + " creada. Registre los pagos de sus cuotas.");
    }

    // ========================================================================
    // AUXILIARES
    // ========================================================================
    private void registrarOrganizador() {
        Usuario nuevo = UsuarioDialog.show(this, services.catalogo);
        if (nuevo == null) {
            return;
        }
        refreshOrganizers(nuevo);
        showSuccess("Usuario \"" + nuevo.getNombreCompleto() + "\" registrado como organizador activo.");
    }

    private void eliminarOrganizador() {
        Usuario usuario = activeOrganizer;
        if (usuario == null) {
            showError("No hay un organizador seleccionado para eliminar.");
            JOptionPane.showMessageDialog(this,
                    "Seleccione un organizador activo en la parte superior.",
                    "Eliminar usuario", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String mensaje = ("¿Eliminar definitivamente al usuario «%s» (documento %s)?\n\n"
                + "Solo se eliminará si no tiene reservas como organizador ni cuotas como participante.")
                .formatted(usuario.getNombreCompleto(), usuario.getDocumento());
        int opcion = JOptionPane.showConfirmDialog(this, mensaje, "Eliminar usuario",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (opcion != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            services.catalogo.eliminarUsuario(usuario.getId());
            refreshOrganizers(null);
            if (reservaFormPanel != null) {
                reservaFormPanel.onShown();
            }
            showSuccess("Usuario «" + usuario.getNombreCompleto() + "» eliminado de PostgreSQL.");
        } catch (BusinessException e) {
            showError(e.getMessage());
            JOptionPane.showMessageDialog(this, e.getMessage(),
                    "No se pudo eliminar el usuario", JOptionPane.WARNING_MESSAGE);
        } catch (DataAccessException e) {
            showError("Error de base de datos al eliminar el usuario: " + e.getMessage());
            JOptionPane.showMessageDialog(this,
                    "No se pudo eliminar el usuario en PostgreSQL.\n" + e.getMessage(),
                    "Error de conexión", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void actualizarEstadoConexion(boolean conectado) {
        lblEstadoDb.setText(conectado ? "●  PostgreSQL conectado" : "●  Sin conexión a PostgreSQL");
        lblEstadoDb.setForeground(conectado ? UiTheme.SUCCESS : UiTheme.DANGER);
    }

    private void mostrarBanner(String mensaje, boolean error) {
        banner.setText("<html><body style='width: 780px'>" + mensaje + "</body></html>");
        banner.setBackground(error ? UiTheme.DANGER_SOFT : UiTheme.SUCCESS_SOFT);
        banner.setForeground(error ? UiTheme.DANGER : UiTheme.SUCCESS);
        bannerHolder.setVisible(true);
        if (bannerTimer != null) {
            bannerTimer.stop();
        }
        bannerTimer = new Timer(8000, e -> {
            bannerHolder.setVisible(false);
            revalidate();
        });
        bannerTimer.setRepeats(false);
        bannerTimer.start();
        revalidate();
    }
}
