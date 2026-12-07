package com.canchas.ui.gui;

import com.canchas.model.Cancha;
import com.canchas.model.Deporte;
import com.canchas.repository.DataAccessException;
import com.canchas.service.BusinessException;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Vista de catálogo: deportes con tarifas y límites, canchas y verificación de
 * disponibilidad horaria. Toda la información proviene de PostgreSQL.
 */
public final class CatalogoPanel extends JPanel implements RefreshablePanel {

    private final GuiContext context;

    private final DefaultTableModel modeloDeportes = new DefaultTableModel(
            new Object[]{"Deporte", "Tarifa/hora", "Mín.", "Máx."}, 0) {
        @Override
        public boolean isCellEditable(int fila, int columna) {
            return false;
        }
    };
    private final DefaultTableModel modeloCanchas = new DefaultTableModel(
            new Object[]{"Cancha", "Deporte", "Ubicación", "Estado"}, 0) {
        @Override
        public boolean isCellEditable(int fila, int columna) {
            return false;
        }
    };

    private final JTable tablaDeportes = new JTable(modeloDeportes);
    private final JTable tablaCanchas = new JTable(modeloCanchas);
    private final JComboBox<Cancha> comboCancha = new JComboBox<>();
    private final JTextField campoFecha = new JTextField(LocalDate.now().plusDays(1).format(UiTheme.FECHA));
    private final JComboBox<String> comboInicio = new JComboBox<>(UiTheme.ETIQUETAS_HORAS);
    private final JComboBox<String> comboFin = new JComboBox<>(UiTheme.ETIQUETAS_HORAS);
    private final UiTheme.Pill pillResultado = new UiTheme.Pill("—", UiTheme.MUTED, UiTheme.BG);
    private final JLabel lblDetalle = UiTheme.muted(" ");
    private final JButton btnVerificar = UiTheme.primaryButton("Verificar disponibilidad");
    private final JButton btnActualizar = UiTheme.secondaryButton("Actualizar catálogo");

    public CatalogoPanel(GuiContext context) {
        this.context = context;
        setOpaque(false);
        setLayout(new BorderLayout());
        construir();
        comboInicio.setSelectedIndex(24); // 18:00
        comboFin.setSelectedIndex(28);    // 20:00
        btnActualizar.addActionListener(e -> onShown());
        btnVerificar.addActionListener(e -> verificar());
    }

    private void construir() {
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                construirIzquierda(), construirDerecha());
        split.setBorder(null);
        split.setOpaque(false);
        split.setDividerSize(14);
        split.setResizeWeight(0.58);
        split.setContinuousLayout(true);
        add(split, BorderLayout.CENTER);
    }

    private JPanel construirIzquierda() {
        JPanel panel = new JPanel(new GridLayout(2, 1, 0, 14));
        panel.setOpaque(false);

        UiTheme.RoundedPanel tarjetaDeportes = UiTheme.card();
        tarjetaDeportes.setLayout(new BorderLayout(0, 12));
        JPanel cabDeportes = new JPanel(new BorderLayout());
        cabDeportes.setOpaque(false);
        cabDeportes.add(UiTheme.cardHeader("Deportes", "Tarifa por hora y límites de participantes"), BorderLayout.WEST);
        JPanel derecha = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 0, 0));
        derecha.setOpaque(false);
        derecha.add(btnActualizar);
        cabDeportes.add(derecha, BorderLayout.EAST);

        UiTheme.styleTable(tablaDeportes);
        int[] anchosDeportes = {150, 110, 60, 60};
        for (int i = 0; i < anchosDeportes.length; i++) {
            tablaDeportes.getColumnModel().getColumn(i).setPreferredWidth(anchosDeportes[i]);
        }
        tarjetaDeportes.add(cabDeportes, BorderLayout.NORTH);
        tarjetaDeportes.add(UiTheme.scroll(tablaDeportes), BorderLayout.CENTER);

        UiTheme.RoundedPanel tarjetaCanchas = UiTheme.card();
        tarjetaCanchas.setLayout(new BorderLayout(0, 12));
        tarjetaCanchas.add(UiTheme.cardHeader("Canchas", "Estado operativo registrado en la BD"), BorderLayout.NORTH);

        UiTheme.styleTable(tablaCanchas);
        int[] anchosCanchas = {180, 100, 180, 110};
        for (int i = 0; i < anchosCanchas.length; i++) {
            tablaCanchas.getColumnModel().getColumn(i).setPreferredWidth(anchosCanchas[i]);
        }
        tarjetaCanchas.add(UiTheme.scroll(tablaCanchas), BorderLayout.CENTER);

        panel.add(tarjetaDeportes);
        panel.add(tarjetaCanchas);
        return panel;
    }

    private JPanel construirDerecha() {
        UiTheme.RoundedPanel tarjeta = UiTheme.card();
        tarjeta.setLayout(new BorderLayout(0, 14));

        UiTheme.styleCombo(comboCancha);
        UiTheme.styleField(campoFecha);
        UiTheme.styleCombo(comboInicio);
        UiTheme.styleCombo(comboFin);
        comboCancha.setRenderer(UiTheme.render((Cancha c) -> c == null ? ""
                : "%s · %s".formatted(c.getNombre(), c.getEstado())));

        btnVerificar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        btnVerificar.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel formulario = new JPanel();
        formulario.setLayout(new BoxLayout(formulario, BoxLayout.Y_AXIS));
        formulario.setOpaque(false);

        formulario.add(UiTheme.fieldGroup("Cancha", comboCancha));
        formulario.add(Box.createVerticalStrut(12));
        formulario.add(UiTheme.fieldGroup("Fecha (AAAA-MM-DD)", campoFecha));
        formulario.add(Box.createVerticalStrut(12));

        JPanel horarios = new JPanel(new GridLayout(1, 2, 12, 0));
        horarios.setOpaque(false);
        horarios.add(UiTheme.fieldGroup("Hora inicio", comboInicio));
        horarios.add(UiTheme.fieldGroup("Hora fin", comboFin));
        horarios.setAlignmentX(Component.LEFT_ALIGNMENT);
        horarios.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        formulario.add(horarios);
        formulario.add(Box.createVerticalStrut(16));
        formulario.add(btnVerificar);
        formulario.add(Box.createVerticalStrut(16));

        JPanel resultado = new JPanel();
        resultado.setOpaque(false);
        resultado.setLayout(new BoxLayout(resultado, BoxLayout.Y_AXIS));
        resultado.setAlignmentX(Component.LEFT_ALIGNMENT);
        pillResultado.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblDetalle.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblDetalle.setBorder(new EmptyBorder(8, 0, 0, 0));
        resultado.add(pillResultado);
        resultado.add(lblDetalle);
        formulario.add(resultado);

        JLabel nota = UiTheme.muted("<html>La verificación considera las reservas activas de la misma "
                + "cancha y fecha; las reservas CANCELADA liberan el horario.</html>");
        nota.setAlignmentX(Component.LEFT_ALIGNMENT);

        tarjeta.add(UiTheme.cardHeader("Verificar disponibilidad",
                "Consulte cruces de horario antes de reservar."), BorderLayout.NORTH);
        tarjeta.add(formulario, BorderLayout.CENTER);
        tarjeta.add(nota, BorderLayout.SOUTH);
        return tarjeta;
    }

    @Override
    public void onShown() {
        try {
            cargarDeportes();
            cargarCanchas();
        } catch (DataAccessException e) {
            context.showError("No se pudo cargar el catálogo desde PostgreSQL: " + e.getMessage());
        }
    }

    private void cargarDeportes() {
        List<Deporte> deportes = context.services().catalogo.listarDeportesActivos();
        modeloDeportes.setRowCount(0);
        for (Deporte deporte : deportes) {
            modeloDeportes.addRow(new Object[]{
                    deporte.getNombre(),
                    UiTheme.money(deporte.getTarifaHora()),
                    deporte.getMinParticipantes(),
                    deporte.getMaxParticipantes()});
        }
    }

    private void cargarCanchas() {
        List<Cancha> canchas = context.services().catalogo.listarTodasLasCanchas();
        Long seleccion = comboCancha.getSelectedItem() == null
                ? null : ((Cancha) comboCancha.getSelectedItem()).getId();

        modeloCanchas.setRowCount(0);
        comboCancha.removeAllItems();
        java.util.Map<Long, String> nombresDeporte = new java.util.HashMap<>();
        for (Deporte deporte : context.services().catalogo.listarDeportesActivos()) {
            nombresDeporte.put(deporte.getId(), deporte.getNombre());
        }
        for (Cancha cancha : canchas) {
            modeloCanchas.addRow(new Object[]{
                    cancha.getNombre(),
                    nombresDeporte.getOrDefault(cancha.getDeporteId(), "—"),
                    cancha.getUbicacion() == null || cancha.getUbicacion().isBlank() ? "—" : cancha.getUbicacion(),
                    cancha.getEstado().name()});
            comboCancha.addItem(cancha);
        }
        if (seleccion != null) {
            for (int i = 0; i < comboCancha.getItemCount(); i++) {
                if (comboCancha.getItemAt(i).getId().equals(seleccion)) {
                    comboCancha.setSelectedIndex(i);
                    break;
                }
            }
        }
        comboCancha.setEnabled(comboCancha.getItemCount() > 0);
    }

    private void verificar() {
        try {
            Cancha cancha = comboCancha.getSelectedItem() == null
                    ? null : (Cancha) comboCancha.getSelectedItem();
            if (cancha == null) {
                throw new BusinessException("Seleccione una cancha para verificar disponibilidad.");
            }
            LocalDate fecha;
            try {
                fecha = LocalDate.parse(campoFecha.getText().trim());
            } catch (DateTimeParseException e) {
                throw new BusinessException("La fecha no es válida. Use el formato AAAA-MM-DD.");
            }
            java.time.LocalTime inicio = UiTheme.HORAS_MEDIA[comboInicio.getSelectedIndex()];
            java.time.LocalTime fin = UiTheme.HORAS_MEDIA[comboFin.getSelectedIndex()];
            if (!fin.isAfter(inicio)) {
                throw new BusinessException("La hora de fin debe ser posterior a la hora de inicio.");
            }

            boolean libre = context.services().reservas.verificarDisponibilidad(
                    cancha.getId(), fecha, inicio, fin);
            String rango = "%s · %s de %s a %s".formatted(
                    cancha.getNombre(), UiTheme.FECHA_LARGA.format(fecha),
                    UiTheme.hora(inicio), UiTheme.hora(fin));

            if (libre) {
                pillResultado.setText("Disponible");
                pillResultado.setColores(UiTheme.SUCCESS, UiTheme.SUCCESS_SOFT);
                StringBuilder detalle = new StringBuilder(rango);
                context.services().catalogo.buscarDeportePorId(cancha.getDeporteId()).ifPresent(deporte -> {
                    BigDecimal horas = context.services().reservas.calcularHorasDuracion(inicio, fin);
                    BigDecimal total = context.services().reservas.calcularMontoTotal(deporte, inicio, fin);
                    detalle.append("<br>Tarifa ").append(UiTheme.money(deporte.getTarifaHora()))
                            .append("/hora · ").append(UiTheme.horas(horas)).append(" h · total ")
                            .append(UiTheme.money(total));
                });
                lblDetalle.setText("<html>" + detalle + "</html>");
                context.showSuccess("Horario disponible: " + rango + ".");
            } else {
                pillResultado.setText("No disponible");
                pillResultado.setColores(UiTheme.DANGER, UiTheme.DANGER_SOFT);
                lblDetalle.setText("<html>" + rango
                        + "<br>La cancha está ocupada en esa franja o no está DISPONIBLE.</html>");
                context.showError("No hay disponibilidad para " + rango + ".");
            }
        } catch (BusinessException e) {
            pillResultado.setText("Revisar datos");
            pillResultado.setColores(UiTheme.WARNING, UiTheme.WARNING_SOFT);
            lblDetalle.setText("<html>" + e.getMessage() + "</html>");
            context.showError(e.getMessage());
        } catch (DataAccessException e) {
            pillResultado.setText("Error de BD");
            pillResultado.setColores(UiTheme.DANGER, UiTheme.DANGER_SOFT);
            lblDetalle.setText("<html>No se pudo consultar PostgreSQL: " + e.getMessage() + "</html>");
            context.showError("No se pudo verificar la disponibilidad: " + e.getMessage());
        }
    }

    private JScrollPane scroll(JTable tabla) {
        return UiTheme.scroll(tabla);
    }
}
