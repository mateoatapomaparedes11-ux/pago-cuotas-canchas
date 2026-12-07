package com.canchas.ui.gui;

import com.canchas.model.Usuario;
import com.canchas.repository.DataAccessException;
import com.canchas.service.BusinessException;
import com.canchas.service.CatalogoService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Window;

/**
 * Diálogo modal para registrar un usuario nuevo directamente en PostgreSQL.
 */
public final class UsuarioDialog extends JDialog {

    private final CatalogoService catalogo;
    private final JTextField campoNombre = new JTextField();
    private final JTextField campoEmail = new JTextField();
    private final JTextField campoTelefono = new JTextField();
    private final JTextField campoDocumento = new JTextField();
    private final JLabel lblError = new JLabel(" ");
    private Usuario resultado;

    private UsuarioDialog(Window owner, CatalogoService catalogo) {
        super(owner, "Registrar usuario", ModalityType.APPLICATION_MODAL);
        this.catalogo = catalogo;
        construir();
    }

    public static Usuario show(Component parent, CatalogoService catalogo) {
        Window owner = parent instanceof Window
                ? (Window) parent
                : SwingUtilities.getWindowAncestor(parent);
        UsuarioDialog dialogo = new UsuarioDialog(owner, catalogo);
        dialogo.setVisible(true);
        return dialogo.resultado;
    }

    private void construir() {
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        UiTheme.RoundedPanel tarjeta = UiTheme.card(24);
        tarjeta.setLayout(new BoxLayout(tarjeta, BoxLayout.Y_AXIS));
        JLabel titulo = UiTheme.h2("Nuevo usuario");
        titulo.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel subtitulo = UiTheme.muted("Los datos se guardan en PostgreSQL.");
        subtitulo.setAlignmentX(Component.LEFT_ALIGNMENT);

        UiTheme.styleField(campoNombre);
        UiTheme.styleField(campoEmail);
        UiTheme.styleField(campoTelefono);
        UiTheme.styleField(campoDocumento);

        lblError.setFont(UiTheme.SMALL);
        lblError.setForeground(UiTheme.DANGER);
        lblError.setAlignmentX(Component.LEFT_ALIGNMENT);

        tarjeta.add(titulo);
        tarjeta.add(Box.createVerticalStrut(4));
        tarjeta.add(subtitulo);
        tarjeta.add(Box.createVerticalStrut(18));
        tarjeta.add(UiTheme.fieldGroup("Nombre completo *", campoNombre));
        tarjeta.add(Box.createVerticalStrut(12));
        tarjeta.add(UiTheme.fieldGroup("Email *", campoEmail));
        tarjeta.add(Box.createVerticalStrut(12));
        tarjeta.add(UiTheme.fieldGroup("Teléfono (opcional)", campoTelefono));
        tarjeta.add(Box.createVerticalStrut(12));
        tarjeta.add(UiTheme.fieldGroup("Documento *", campoDocumento));
        tarjeta.add(Box.createVerticalStrut(8));
        tarjeta.add(lblError);
        tarjeta.add(Box.createVerticalStrut(14));

        UiTheme.RoundedButton btnCancelar = UiTheme.secondaryButton("Cancelar");
        btnCancelar.addActionListener(e -> dispose());
        UiTheme.RoundedButton btnRegistrar = UiTheme.primaryButton("Registrar usuario");
        btnRegistrar.addActionListener(e -> registrar());

        JPanel acciones = new JPanel();
        acciones.setLayout(new BoxLayout(acciones, BoxLayout.X_AXIS));
        acciones.setOpaque(false);
        acciones.setAlignmentX(Component.LEFT_ALIGNMENT);
        acciones.add(Box.createHorizontalGlue());
        acciones.add(btnCancelar);
        acciones.add(Box.createHorizontalStrut(10));
        acciones.add(btnRegistrar);
        tarjeta.add(acciones);

        JPanel raiz = new JPanel(new BorderLayout());
        raiz.setBackground(UiTheme.BG);
        raiz.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        raiz.add(tarjeta, BorderLayout.CENTER);
        setContentPane(raiz);

        JRootPane root = getRootPane();
        root.setDefaultButton(btnRegistrar);

        setPreferredSize(new Dimension(440, 470));
        pack();
        setResizable(false);
        setLocationRelativeTo(getOwner());
    }

    private void registrar() {
        try {
            Usuario creado = catalogo.registrarUsuario(
                    campoNombre.getText(),
                    campoEmail.getText(),
                    campoTelefono.getText(),
                    campoDocumento.getText());
            resultado = creado;
            dispose();
        } catch (BusinessException e) {
            lblError.setText("<html>" + e.getMessage() + "</html>");
        } catch (DataAccessException e) {
            lblError.setText("<html>No se pudo guardar en la base de datos: " + e.getMessage() + "</html>");
        }
    }
}
