package com.canchas.ui.gui;

import com.canchas.config.DatabaseConfig;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;
import java.io.OutputStream;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Diálogo modal que aparece cuando la aplicación no puede conectarse a PostgreSQL.
 * Permite ingresar host, puerto, base, usuario y contraseña, probar la conexión y
 * guardar las credenciales en un {@code db.properties} local para próximos arranques.
 */
final class ConexionDialog extends JDialog {

    private static final Pattern URL_JDBC = Pattern.compile(
            "jdbc:postgresql://([^:/?]+)(?::(\\d+))?/([^?]+)");

    private final JTextField campoHost = new JTextField();
    private final JTextField campoPuerto = new JTextField();
    private final JTextField campoBase = new JTextField();
    private final JTextField campoUsuario = new JTextField();
    private final JPasswordField campoPassword = new JPasswordField();
    private final JCheckBox guardar = new JCheckBox("Guardar credenciales en db.properties local");
    private final JLabel lblError = new JLabel(" ");
    private final JLabel lblResultado = new JLabel(" ");
    private DatabaseConfig configurado;

    private ConexionDialog(DatabaseConfig actual) {
        super((Frame) null, "Configurar conexión a PostgreSQL", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);
        prellenar(actual);
        construirInterfaz();
        pack();
        setLocationRelativeTo(null);
    }

    /**
     * Muestra el diálogo y devuelve la configuración que conectó correctamente.
     * Si el usuario cancela o la conexión sigue fallando, retorna la configuración original.
     */
    static DatabaseConfig configurar(DatabaseConfig actual) {
        if (SwingUtilities.isEventDispatchThread()) {
            return mostrar(actual);
        }
        DatabaseConfig[] resultado = {actual};
        try {
            SwingUtilities.invokeAndWait(() -> resultado[0] = mostrar(actual));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (InvocationTargetException ignored) {
            // Se conserva la configuración original.
        }
        return resultado[0];
    }

    private static DatabaseConfig mostrar(DatabaseConfig actual) {
        ConexionDialog dialogo = new ConexionDialog(actual);
        dialogo.setVisible(true);
        return dialogo.configurado != null ? dialogo.configurado : actual;
    }

    private void prellenar(DatabaseConfig actual) {
        String host = DatabaseConfig.DEFAULT_HOST;
        String puerto = DatabaseConfig.DEFAULT_PORT;
        String base = DatabaseConfig.DEFAULT_DB_NAME;
        Matcher matcher = URL_JDBC.matcher(actual.getUrl());
        if (matcher.find()) {
            host = matcher.group(1);
            puerto = matcher.group(2) == null ? DatabaseConfig.DEFAULT_PORT : matcher.group(2);
            base = matcher.group(3);
        }
        campoHost.setText(host);
        campoHost.setColumns(14);
        campoPuerto.setText(puerto);
        campoPuerto.setColumns(6);
        campoBase.setText(base);
        campoBase.setColumns(18);
        campoUsuario.setText(actual.getUser());
        campoUsuario.setColumns(14);
        campoPassword.setColumns(18);
        guardar.setSelected(true);
    }

    private void construirInterfaz() {
        JPanel contenido = new JPanel();
        contenido.setBackground(UiTheme.BG);
        contenido.setLayout(new BoxLayout(contenido, BoxLayout.Y_AXIS));
        contenido.setBorder(new EmptyBorder(20, 22, 18, 22));

        JLabel titulo = UiTheme.h1("Conectar a PostgreSQL");
        titulo.setAlignmentX(LEFT_ALIGNMENT);
        JLabel ayuda = UiTheme.muted("<html>No fue posible conectar con las credenciales actuales.<br>"
                + "Ingrese los datos de su instalación local de PostgreSQL.</html>");
        ayuda.setAlignmentX(LEFT_ALIGNMENT);

        UiTheme.styleField(campoHost);
        UiTheme.styleField(campoPuerto);
        UiTheme.styleField(campoBase);
        UiTheme.styleField(campoUsuario);
        UiTheme.styleField(campoPassword);

        JPanel hostPuerto = new JPanel(new GridLayout(1, 2, 12, 0));
        hostPuerto.setOpaque(false);
        hostPuerto.add(UiTheme.fieldGroup("Host", campoHost));
        hostPuerto.add(UiTheme.fieldGroup("Puerto", campoPuerto));
        hostPuerto.setAlignmentX(LEFT_ALIGNMENT);
        hostPuerto.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));

        guardar.setOpaque(false);
        guardar.setFont(UiTheme.SMALL);
        guardar.setForeground(UiTheme.MUTED);
        guardar.setAlignmentX(LEFT_ALIGNMENT);

        lblError.setFont(UiTheme.SMALL);
        lblError.setForeground(UiTheme.DANGER);
        lblError.setAlignmentX(LEFT_ALIGNMENT);
        lblResultado.setFont(UiTheme.SMALL_BOLD);
        lblResultado.setForeground(UiTheme.SUCCESS);
        lblResultado.setAlignmentX(LEFT_ALIGNMENT);

        UiTheme.RoundedButton btnCancelar = UiTheme.secondaryButton("Cancelar");
        btnCancelar.addActionListener(e -> dispose());
        UiTheme.RoundedButton btnProbar = UiTheme.primaryButton("Probar conexión");
        btnProbar.addActionListener(e -> probar());
        getRootPane().setDefaultButton(btnProbar);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        botones.setOpaque(false);
        botones.setAlignmentX(LEFT_ALIGNMENT);
        botones.add(btnCancelar);
        botones.add(btnProbar);

        contenido.add(titulo);
        contenido.add(Box.createVerticalStrut(6));
        contenido.add(ayuda);
        contenido.add(Box.createVerticalStrut(16));
        contenido.add(hostPuerto);
        contenido.add(Box.createVerticalStrut(10));
        contenido.add(UiTheme.fieldGroup("Base de datos", campoBase));
        contenido.add(Box.createVerticalStrut(10));
        contenido.add(UiTheme.fieldGroup("Usuario", campoUsuario));
        contenido.add(Box.createVerticalStrut(10));
        contenido.add(UiTheme.fieldGroup("Contraseña", campoPassword));
        contenido.add(Box.createVerticalStrut(10));
        contenido.add(guardar);
        contenido.add(Box.createVerticalStrut(8));
        contenido.add(lblError);
        contenido.add(lblResultado);
        contenido.add(Box.createVerticalStrut(14));
        contenido.add(botones);

        JPanel raiz = new JPanel(new BorderLayout());
        raiz.setBackground(UiTheme.BG);
        raiz.add(contenido, BorderLayout.CENTER);
        setContentPane(raiz);
    }

    private void probar() {
        lblError.setText(" ");
        lblResultado.setText(" ");
        String host = campoHost.getText().trim();
        String puerto = campoPuerto.getText().trim();
        String base = campoBase.getText().trim();
        String usuario = campoUsuario.getText().trim();
        String password = new String(campoPassword.getPassword());

        if (host.isEmpty() || base.isEmpty() || usuario.isEmpty()) {
            lblError.setText("Host, base de datos y usuario son obligatorios.");
            return;
        }
        if (!puerto.matches("\\d{2,5}")) {
            lblError.setText("El puerto debe ser un número válido (por ejemplo 5432).");
            return;
        }

        String url = "jdbc:postgresql://%s:%s/%s".formatted(host, puerto, base);
        DatabaseConfig candidato = new DatabaseConfig(url, usuario, password);
        Optional<String> error = candidato.diagnosticarConexion(5);
        if (error.isPresent()) {
            lblError.setText("<html><body style='width: 400px'>" + error.get() + "</body></html>");
            return;
        }

        configurado = candidato;
        if (guardar.isSelected()) {
            String destino = guardarCredenciales(host, puerto, base, usuario, password);
            if (destino == null) {
                JOptionPane.showMessageDialog(this,
                        "La conexión funcionó, pero no se pudieron guardar las credenciales.\n"
                                + "Se usarán solo en esta sesión.",
                        "Conexión establecida", JOptionPane.WARNING_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(this,
                        "Conexión establecida correctamente.\nCredenciales guardadas en:\n" + destino,
                        "Conexión establecida", JOptionPane.INFORMATION_MESSAGE);
            }
        } else {
            JOptionPane.showMessageDialog(this,
                    "Conexión establecida. Las credenciales se usarán solo en esta sesión.",
                    "Conexión establecida", JOptionPane.INFORMATION_MESSAGE);
        }
        dispose();
    }

    private static String guardarCredenciales(String host, String puerto, String base,
                                              String usuario, String password) {
        Properties props = new Properties();
        props.setProperty("db.host", host);
        props.setProperty("db.port", puerto);
        props.setProperty("db.name", base);
        props.setProperty("db.user", usuario);
        props.setProperty("db.password", password);

        Path destino = Path.of(System.getProperty("user.dir", "."), DatabaseConfig.CONFIG_FILE_NAME);
        try (OutputStream out = Files.newOutputStream(destino)) {
            props.store(out, "Conexión local de Pago de Cuotas - no compartir este archivo");
            return destino.toAbsolutePath().toString();
        } catch (Exception e) {
            return null;
        }
    }
}
