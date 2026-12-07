package com.canchas.ui.gui;

import com.canchas.model.Cancha;
import com.canchas.model.Deporte;
import com.canchas.model.EstadoCuota;
import com.canchas.model.EstadoReserva;
import com.canchas.model.MedioPago;
import com.canchas.model.Reserva;
import com.canchas.repository.DataAccessException;
import com.canchas.service.BusinessException;
import com.canchas.service.DetalleCuotaParticipante;
import com.canchas.service.ResumenPagosReserva;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Vista de reservas: lista de reservas, detalle de cuotas, registro de pagos y
 * resumen de recaudación. Todos los datos se consultan a PostgreSQL tras cada cambio.
 */
public final class ReservasPanel extends JPanel implements RefreshablePanel {

    private final GuiContext context;

    private final ReservaTablaModel modeloReservas = new ReservaTablaModel();
    private final JTable tablaReservas = new JTable(modeloReservas);
    private final CuotaTablaModel modeloCuotas = new CuotaTablaModel();
    private final JTable tablaCuotas = new JTable(modeloCuotas);

    private final JLabel lblTitulo = UiTheme.h2("Sin reserva seleccionada");
    private final JLabel lblMeta = UiTheme.muted("Seleccione una reserva de la lista.");
    private final UiTheme.Pill pillEstado = new UiTheme.Pill("—", UiTheme.MUTED, UiTheme.BG);
    private final JLabel lblTotal = new JLabel(UiTheme.money(BigDecimal.ZERO));
    private final JLabel lblRecaudado = new JLabel(UiTheme.money(BigDecimal.ZERO));
    private final JLabel lblPendiente = new JLabel(UiTheme.money(BigDecimal.ZERO));
    private final JProgressBar progreso = UiTheme.progressBar();
    private final JLabel lblProgreso = UiTheme.muted(" ");
    private final JButton btnPagar = UiTheme.primaryButton("Registrar pago");
    private final JButton btnRefrescar = UiTheme.secondaryButton("Actualizar");
    private final JButton btnCancelar = UiTheme.secondaryButton("Cancelar reserva");
    private final JButton btnEliminar = UiTheme.secondaryButton("Eliminar reserva");

    private ResumenPagosReserva detalleActual;
    private Long seleccionId;
    private boolean cargando;

    public ReservasPanel(GuiContext context) {
        this.context = context;
        setOpaque(false);
        setLayout(new BorderLayout());
        construir();
        registrarEventos();
    }

    private void construir() {
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                construirPanelLista(), construirPanelDetalle());
        split.setBorder(null);
        split.setOpaque(false);
        split.setDividerSize(14);
        split.setResizeWeight(0.42);
        split.setContinuousLayout(true);
        add(split, BorderLayout.CENTER);
    }

    private JPanel construirPanelLista() {
        UiTheme.RoundedPanel tarjeta = UiTheme.card();
        tarjeta.setLayout(new BorderLayout(0, 12));
        tarjeta.setMinimumSize(new Dimension(380, 300));

        JPanel cabecera = new JPanel(new BorderLayout());
        cabecera.setOpaque(false);
        cabecera.add(UiTheme.cardHeader("Reservas", "Datos actualizados desde PostgreSQL"), BorderLayout.WEST);
        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        derecha.setOpaque(false);
        derecha.add(btnRefrescar);
        cabecera.add(derecha, BorderLayout.EAST);

        UiTheme.styleTable(tablaReservas);
        int[] anchos = {44, 82, 96, 150, 82, 96, 96};
        for (int i = 0; i < anchos.length; i++) {
            tablaReservas.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        }

        tarjeta.add(cabecera, BorderLayout.NORTH);
        tarjeta.add(UiTheme.scroll(tablaReservas), BorderLayout.CENTER);
        return tarjeta;
    }

    private JPanel construirPanelDetalle() {
        UiTheme.RoundedPanel tarjeta = UiTheme.card();
        tarjeta.setLayout(new BorderLayout(0, 14));

        JPanel cabecera = new JPanel();
        cabecera.setLayout(new BoxLayout(cabecera, BoxLayout.Y_AXIS));
        cabecera.setOpaque(false);
        JPanel fila = new JPanel(new BorderLayout());
        fila.setOpaque(false);
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);
        fila.add(lblTitulo, BorderLayout.WEST);
        JPanel pillWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        pillWrap.setOpaque(false);
        pillWrap.add(pillEstado);
        fila.add(pillWrap, BorderLayout.EAST);
        lblMeta.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblMeta.setBorder(new EmptyBorder(4, 0, 0, 0));
        cabecera.add(fila);
        cabecera.add(lblMeta);

        JPanel accionesReserva = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        accionesReserva.setOpaque(false);
        accionesReserva.setAlignmentX(Component.LEFT_ALIGNMENT);
        accionesReserva.setBorder(new EmptyBorder(10, 0, 0, 0));
        btnEliminar.setForeground(UiTheme.DANGER);
        btnCancelar.setEnabled(false);
        btnEliminar.setEnabled(false);
        accionesReserva.add(btnCancelar);
        accionesReserva.add(btnEliminar);
        cabecera.add(accionesReserva);

        JPanel centro = new JPanel();
        centro.setLayout(new BoxLayout(centro, BoxLayout.Y_AXIS));
        centro.setOpaque(false);

        JPanel montos = new JPanel(new GridLayout(1, 3, 10, 0));
        montos.setOpaque(false);
        montos.setAlignmentX(Component.LEFT_ALIGNMENT);
        montos.setMaximumSize(new Dimension(Integer.MAX_VALUE, 78));
        montos.add(montoCard("Total", lblTotal, UiTheme.TEXT));
        montos.add(montoCard("Recaudado", lblRecaudado, UiTheme.SUCCESS));
        montos.add(montoCard("Falta por pagar", lblPendiente, UiTheme.WARNING));

        lblProgreso.setAlignmentX(Component.LEFT_ALIGNMENT);
        progreso.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel filaCuotas = new JPanel(new BorderLayout());
        filaCuotas.setOpaque(false);
        filaCuotas.setAlignmentX(Component.LEFT_ALIGNMENT);
        filaCuotas.add(UiTheme.h2("Cuotas"), BorderLayout.WEST);
        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        derecha.setOpaque(false);
        derecha.add(btnPagar);
        filaCuotas.add(derecha, BorderLayout.EAST);

        UiTheme.styleTable(tablaCuotas);
        tablaCuotas.getColumnModel().getColumn(3).setCellRenderer(new EstadoCuotaRenderer());
        int[] anchos = {56, 150, 82, 82, 130, 104, 110};
        for (int i = 0; i < anchos.length; i++) {
            tablaCuotas.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        }

        centro.add(montos);
        centro.add(Box.createVerticalStrut(14));
        centro.add(lblProgreso);
        centro.add(Box.createVerticalStrut(6));
        centro.add(progreso);
        centro.add(Box.createVerticalStrut(14));
        centro.add(filaCuotas);
        centro.add(Box.createVerticalStrut(6));
        centro.add(UiTheme.scroll(tablaCuotas));

        tarjeta.add(cabecera, BorderLayout.NORTH);
        tarjeta.add(centro, BorderLayout.CENTER);
        return tarjeta;
    }

    private JPanel montoCard(String titulo, JLabel valor, Color color) {
        UiTheme.RoundedPanel panel = new UiTheme.RoundedPanel(12, UiTheme.BG, UiTheme.BORDER);
        panel.setBorder(new EmptyBorder(11, 14, 11, 14));
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        JLabel etiqueta = UiTheme.muted(titulo);
        etiqueta.setAlignmentX(Component.LEFT_ALIGNMENT);
        valor.setFont(UiTheme.NUMBER);
        valor.setForeground(color);
        valor.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(etiqueta);
        panel.add(Box.createVerticalStrut(4));
        panel.add(valor);
        return panel;
    }

    private void registrarEventos() {
        btnRefrescar.addActionListener(e -> cargarReservasYDetalle());
        btnPagar.addActionListener(e -> registrarPago());
        btnCancelar.addActionListener(e -> cancelarReserva());
        btnEliminar.addActionListener(e -> eliminarReserva());
        tablaReservas.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || cargando) {
                return;
            }
            int fila = tablaReservas.getSelectedRow();
            if (fila >= 0) {
                seleccionId = modeloReservas.fila(fila).id();
                cargarDetalle(seleccionId);
            }
        });
        tablaCuotas.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                actualizarBotonPago();
            }
        });
    }

    @Override
    public void onShown() {
        cargarReservasYDetalle();
    }

    public void seleccionarReserva(long reservaId) {
        this.seleccionId = reservaId;
        cargarReservasYDetalle();
    }

    private void cargarReservasYDetalle() {
        try {
            List<Reserva> reservas = context.services().reservas.listarTodasLasReservas();
            List<Cancha> canchas = context.services().catalogo.listarTodasLasCanchas();
            List<Deporte> deportes = context.services().catalogo.listarDeportesActivos();

            Map<Long, Cancha> canchaPorId = new HashMap<>();
            for (Cancha cancha : canchas) {
                canchaPorId.put(cancha.getId(), cancha);
            }
            Map<Long, String> deportePorId = new HashMap<>();
            for (Deporte deporte : deportes) {
                deportePorId.put(deporte.getId(), deporte.getNombre());
            }

            List<ReservaFila> filas = new ArrayList<>();
            for (Reserva reserva : reservas) {
                Cancha cancha = canchaPorId.get(reserva.getCanchaId());
                String nombreCancha = cancha == null ? "Cancha #" + reserva.getCanchaId() : cancha.getNombre();
                String nombreDeporte = cancha == null ? "—" : deportePorId.getOrDefault(cancha.getDeporteId(), "—");
                filas.add(new ReservaFila(reserva.getId(),
                        UiTheme.FECHA_LARGA.format(reserva.getFecha()),
                        UiTheme.hora(reserva.getHoraInicio()) + "–" + UiTheme.hora(reserva.getHoraFin()),
                        nombreCancha, nombreDeporte, reserva.getEstado(), reserva.getMontoTotal()));
            }

            cargando = true;
            modeloReservas.setFilas(filas);
            if (filas.isEmpty()) {
                seleccionId = null;
            } else {
                int indice = 0;
                if (seleccionId != null) {
                    for (int i = 0; i < filas.size(); i++) {
                        if (filas.get(i).id() == seleccionId) {
                            indice = i;
                            break;
                        }
                    }
                }
                tablaReservas.setRowSelectionInterval(indice, indice);
                seleccionId = filas.get(indice).id();
            }
        } catch (DataAccessException e) {
            context.showError("No se pudieron cargar las reservas: " + e.getMessage());
            cargando = true;
            modeloReservas.setFilas(List.of());
            seleccionId = null;
        } finally {
            cargando = false;
        }
        if (seleccionId != null) {
            cargarDetalle(seleccionId);
        } else {
            limpiarDetalle();
        }
    }

    private void cargarDetalle(long reservaId) {
        try {
            ResumenPagosReserva resumen = context.services().cuotas.consultarEstadoPagos(reservaId);
            detalleActual = resumen;
            actualizarDetalle(resumen);
        } catch (BusinessException e) {
            context.showError(e.getMessage());
            limpiarDetalle();
        } catch (DataAccessException e) {
            context.showError("No se pudo consultar el estado de pagos: " + e.getMessage());
            limpiarDetalle();
        }
    }

    private void actualizarDetalle(ResumenPagosReserva resumen) {
        lblTitulo.setText(resumen.nombreCancha());
        lblMeta.setText("%s · %s · %s a %s".formatted(
                resumen.nombreDeporte(), UiTheme.FECHA_LARGA.format(resumen.fecha()),
                UiTheme.hora(resumen.horaInicio()), UiTheme.hora(resumen.horaFin())));

        pillEstado.setText(resumen.estadoReserva().name());
        switch (resumen.estadoReserva()) {
            case CONFIRMADA -> pillEstado.setColores(UiTheme.SUCCESS, UiTheme.SUCCESS_SOFT);
            case PENDIENTE -> pillEstado.setColores(UiTheme.WARNING, UiTheme.WARNING_SOFT);
            case CANCELADA -> pillEstado.setColores(UiTheme.DANGER, UiTheme.DANGER_SOFT);
        }

        lblTotal.setText(UiTheme.money(resumen.montoTotal()));
        lblRecaudado.setText(UiTheme.money(resumen.recaudado()));
        lblPendiente.setText(UiTheme.money(resumen.pendiente()));
        lblProgreso.setText("%d de %d cuotas pagadas · %s".formatted(
                resumen.cuotasPagadas(), resumen.totalParticipantes(),
                resumen.estadoReserva() == EstadoReserva.CONFIRMADA
                        ? "reserva confirmada" : "faltan pagos"));

        int porcentaje = 0;
        if (resumen.montoTotal() != null && resumen.montoTotal().signum() > 0) {
            porcentaje = resumen.recaudado().multiply(BigDecimal.valueOf(100))
                    .divide(resumen.montoTotal(), 0, RoundingMode.HALF_UP)
                    .intValue();
        }
        progreso.setValue(Math.max(0, Math.min(100, porcentaje)));
        progreso.setForeground(resumen.estadoReserva() == EstadoReserva.CONFIRMADA
                ? UiTheme.SUCCESS : UiTheme.ACCENT);

        btnCancelar.setEnabled(resumen.estadoReserva() != EstadoReserva.CANCELADA);
        btnEliminar.setEnabled(true);

        List<DetalleCuotaParticipante> todas = new ArrayList<>(resumen.pagados());
        todas.addAll(resumen.faltanPorPagar());
        todas.sort(Comparator.comparing(DetalleCuotaParticipante::cuotaId));

        List<CuotaFila> filas = new ArrayList<>();
        for (DetalleCuotaParticipante detalle : todas) {
            filas.add(new CuotaFila(detalle.cuotaId(),
                    detalle.nombreParticipante(), detalle.montoCuota(), detalle.estado(),
                    detalle.fechaPago(), detalle.medioPago(), detalle.numeroOperacion()));
        }
        modeloCuotas.setFilas(filas);
        actualizarBotonPago();
    }

    private void limpiarDetalle() {
        detalleActual = null;
        lblTitulo.setText("Sin reserva seleccionada");
        lblMeta.setText("Seleccione una reserva de la lista.");
        pillEstado.setText("—");
        pillEstado.setColores(UiTheme.MUTED, UiTheme.BG);
        lblTotal.setText(UiTheme.money(BigDecimal.ZERO));
        lblRecaudado.setText(UiTheme.money(BigDecimal.ZERO));
        lblPendiente.setText(UiTheme.money(BigDecimal.ZERO));
        lblProgreso.setText(" ");
        progreso.setValue(0);
        modeloCuotas.setFilas(List.of());
        btnPagar.setEnabled(false);
        btnCancelar.setEnabled(false);
        btnEliminar.setEnabled(false);
    }

    private void actualizarBotonPago() {
        int fila = tablaCuotas.getSelectedRow();
        boolean habilitado = fila >= 0
                && detalleActual != null
                && detalleActual.estadoReserva() != EstadoReserva.CANCELADA
                && modeloCuotas.fila(fila).estado() == EstadoCuota.PENDIENTE;
        btnPagar.setEnabled(habilitado);
    }

    private void registrarPago() {
        int fila = tablaCuotas.getSelectedRow();
        if (fila < 0) {
            context.showError("Seleccione una cuota pendiente de la tabla.");
            return;
        }
        CuotaFila cuota = modeloCuotas.fila(fila);
        if (cuota.estado() != EstadoCuota.PENDIENTE) {
            context.showError("La cuota seleccionada ya está pagada.");
            return;
        }
        PagoInput input = pedirDatosPago(cuota);
        if (input == null) {
            return;
        }
        EstadoReserva estadoAnterior = detalleActual == null ? null : detalleActual.estadoReserva();
        try {
            context.services().cuotas.registrarPago(
                    cuota.cuotaId(), input.medio(), input.operacion(), input.fecha());
        } catch (BusinessException e) {
            context.showError(e.getMessage());
            JOptionPane.showMessageDialog(this, e.getMessage(),
                    "No se pudo registrar el pago", JOptionPane.WARNING_MESSAGE);
            return;
        } catch (DataAccessException e) {
            context.showError("Error de base de datos al registrar el pago: " + e.getMessage());
            JOptionPane.showMessageDialog(this,
                    "No se pudo registrar el pago en PostgreSQL.\n" + e.getMessage(),
                    "Error de conexión", JOptionPane.ERROR_MESSAGE);
            return;
        }

        cargarReservasYDetalle();
        if (detalleActual != null
                && detalleActual.estadoReserva() == EstadoReserva.CONFIRMADA
                && estadoAnterior != EstadoReserva.CONFIRMADA) {
            context.showSuccess("Pago registrado. La reserva #" + detalleActual.reservaId()
                    + " pasó a CONFIRMADA automáticamente.");
            JOptionPane.showMessageDialog(this,
                    "Todas las cuotas están pagadas.\nLa reserva #" + detalleActual.reservaId()
                            + " fue CONFIRMADA automáticamente.",
                    "Reserva confirmada", JOptionPane.INFORMATION_MESSAGE);
        } else {
            context.showSuccess("Pago de la cuota " + cuota.cuotaId() + " registrado correctamente.");
        }
    }

    private void cancelarReserva() {
        if (detalleActual == null) {
            context.showError("Seleccione una reserva para cancelar.");
            return;
        }
        if (detalleActual.estadoReserva() == EstadoReserva.CANCELADA) {
            context.showError("La reserva #" + detalleActual.reservaId() + " ya se encuentra cancelada.");
            return;
        }
        long reservaId = detalleActual.reservaId();
        String mensaje = ("¿Cancelar la reserva #%d de %s el %s (%s a %s)?\n\n"
                + "El horario quedará libre para nuevas reservas y las cuotas pendientes ya no podrán pagarse.")
                .formatted(reservaId, detalleActual.nombreCancha(),
                        UiTheme.FECHA_LARGA.format(detalleActual.fecha()),
                        UiTheme.hora(detalleActual.horaInicio()), UiTheme.hora(detalleActual.horaFin()));
        int opcion = JOptionPane.showConfirmDialog(this, mensaje, "Cancelar reserva",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (opcion != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            context.services().reservas.cancelarReserva(reservaId);
            cargarReservasYDetalle();
            context.showSuccess("Reserva #" + reservaId + " cancelada. El horario quedó liberado.");
        } catch (BusinessException e) {
            context.showError(e.getMessage());
            JOptionPane.showMessageDialog(this, e.getMessage(),
                    "No se pudo cancelar la reserva", JOptionPane.WARNING_MESSAGE);
        } catch (DataAccessException e) {
            context.showError("Error de base de datos al cancelar la reserva: " + e.getMessage());
            JOptionPane.showMessageDialog(this,
                    "No se pudo cancelar la reserva en PostgreSQL.\n" + e.getMessage(),
                    "Error de conexión", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void eliminarReserva() {
        if (detalleActual == null) {
            context.showError("Seleccione una reserva para eliminar.");
            return;
        }
        long reservaId = detalleActual.reservaId();
        String mensaje = ("¿Eliminar definitivamente la reserva #%d de %s el %s (%s a %s)?\n\n"
                + "Se borrarán también sus cuotas y esta acción no se puede deshacer.\n"
                + "Si la reserva ya tiene pagos registrados, use «Cancelar reserva».")
                .formatted(reservaId, detalleActual.nombreCancha(),
                        UiTheme.FECHA_LARGA.format(detalleActual.fecha()),
                        UiTheme.hora(detalleActual.horaInicio()), UiTheme.hora(detalleActual.horaFin()));
        int opcion = JOptionPane.showConfirmDialog(this, mensaje, "Eliminar reserva",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (opcion != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            context.services().reservas.eliminarReserva(reservaId);
            seleccionId = null;
            cargarReservasYDetalle();
            context.showSuccess("Reserva #" + reservaId + " eliminada de PostgreSQL junto con sus cuotas.");
        } catch (BusinessException e) {
            context.showError(e.getMessage());
            JOptionPane.showMessageDialog(this, e.getMessage(),
                    "No se pudo eliminar la reserva", JOptionPane.WARNING_MESSAGE);
        } catch (DataAccessException e) {
            context.showError("Error de base de datos al eliminar la reserva: " + e.getMessage());
            JOptionPane.showMessageDialog(this,
                    "No se pudo eliminar la reserva en PostgreSQL.\n" + e.getMessage(),
                    "Error de conexión", JOptionPane.ERROR_MESSAGE);
        }
    }

    private PagoInput pedirDatosPago(CuotaFila cuota) {
        JTextField campoFecha = new JTextField(LocalDateTime.now().format(UiTheme.FECHA_HORA));
        campoFecha.setColumns(18);
        JComboBox<MedioPago> comboMedio = new JComboBox<>(MedioPago.values());
        JTextField campoOperacion = new JTextField();
        campoOperacion.setColumns(18);
        JLabel lblError = new JLabel(" ");
        lblError.setFont(UiTheme.SMALL);
        lblError.setForeground(UiTheme.DANGER);

        UiTheme.styleField(campoFecha);
        UiTheme.styleCombo(comboMedio);
        UiTheme.styleField(campoOperacion);

        Runnable sincronizar = () -> {
            boolean efectivo = comboMedio.getSelectedItem() == MedioPago.EFECTIVO;
            campoOperacion.setEnabled(!efectivo);
            campoOperacion.setBackground(efectivo ? UiTheme.BG : UiTheme.CARD);
        };
        comboMedio.addActionListener(e -> sincronizar.run());
        sincronizar.run();

        JPanel formulario = new JPanel();
        formulario.setLayout(new BoxLayout(formulario, BoxLayout.Y_AXIS));
        formulario.setOpaque(false);
        formulario.setBorder(new EmptyBorder(6, 6, 6, 6));
        formulario.add(UiTheme.fieldGroup("Fecha de pago (AAAA-MM-DD HH:mm)", campoFecha));
        formulario.add(Box.createVerticalStrut(10));
        formulario.add(UiTheme.fieldGroup("Medio de pago", comboMedio));
        formulario.add(Box.createVerticalStrut(10));
        formulario.add(UiTheme.fieldGroup("Número de operación (obligatorio salvo efectivo)", campoOperacion));
        formulario.add(Box.createVerticalStrut(6));
        formulario.add(lblError);

        String titulo = "Pagar cuota " + cuota.cuotaId() + " · " + UiTheme.money(cuota.monto());
        while (true) {
            int opcion = JOptionPane.showConfirmDialog(this, formulario, titulo,
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (opcion != JOptionPane.OK_OPTION) {
                return null;
            }
            try {
                String textoFecha = campoFecha.getText().trim();
                LocalDateTime fechaPago = textoFecha.isEmpty()
                        ? null : LocalDateTime.parse(textoFecha, UiTheme.FECHA_HORA);
                MedioPago medio = (MedioPago) comboMedio.getSelectedItem();
                String operacion = campoOperacion.getText().trim();
                if (medio != MedioPago.EFECTIVO && operacion.isEmpty()) {
                    throw new IllegalArgumentException(
                            "El número de operación es obligatorio para pagos con " + medio + ".");
                }
                return new PagoInput(fechaPago, medio, operacion.isEmpty() ? null : operacion);
            } catch (DateTimeParseException e) {
                lblError.setText("Fecha inválida. Use el formato AAAA-MM-DD HH:mm.");
            } catch (IllegalArgumentException e) {
                lblError.setText(e.getMessage());
            }
        }
    }

    // ========================================================================
    // MODELOS Y RENDERERS
    // ========================================================================
    private record ReservaFila(long id, String fecha, String horario, String cancha,
                               String deporte, EstadoReserva estado, BigDecimal total) {
    }

    private record CuotaFila(long cuotaId, String participante, BigDecimal monto, EstadoCuota estado,
                             LocalDateTime fechaPago, MedioPago medio, String operacion) {
    }

    private record PagoInput(LocalDateTime fecha, MedioPago medio, String operacion) {
    }

    private static final class ReservaTablaModel extends AbstractTableModel {

        private static final String[] COLUMNAS = {"ID", "Fecha", "Horario", "Cancha", "Deporte", "Estado", "Total"};
        private List<ReservaFila> filas = List.of();

        void setFilas(List<ReservaFila> filas) {
            this.filas = new ArrayList<>(filas);
            fireTableDataChanged();
        }

        ReservaFila fila(int indice) {
            return filas.get(indice);
        }

        @Override
        public int getRowCount() {
            return filas.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNAS.length;
        }

        @Override
        public String getColumnName(int columna) {
            return COLUMNAS[columna];
        }

        @Override
        public Object getValueAt(int fila, int columna) {
            ReservaFila r = filas.get(fila);
            return switch (columna) {
                case 0 -> r.id();
                case 1 -> r.fecha();
                case 2 -> r.horario();
                case 3 -> r.cancha();
                case 4 -> r.deporte();
                case 5 -> r.estado().name();
                case 6 -> UiTheme.money(r.total());
                default -> "";
            };
        }
    }

    private static final class CuotaTablaModel extends AbstractTableModel {

        private static final String[] COLUMNAS =
                {"Cuota", "Participante", "Monto", "Estado", "Fecha de pago", "Medio", "N° operación"};
        private List<CuotaFila> filas = List.of();

        void setFilas(List<CuotaFila> filas) {
            this.filas = new ArrayList<>(filas);
            fireTableDataChanged();
        }

        CuotaFila fila(int indice) {
            return filas.get(indice);
        }

        @Override
        public int getRowCount() {
            return filas.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNAS.length;
        }

        @Override
        public String getColumnName(int columna) {
            return COLUMNAS[columna];
        }

        @Override
        public Object getValueAt(int fila, int columna) {
            CuotaFila c = filas.get(fila);
            return switch (columna) {
                case 0 -> c.cuotaId();
                case 1 -> c.participante();
                case 2 -> UiTheme.money(c.monto());
                case 3 -> c.estado().name();
                case 4 -> c.fechaPago() == null ? "—" : c.fechaPago().format(UiTheme.FECHA_HORA);
                case 5 -> c.medio() == null ? "—" : c.medio().name();
                case 6 -> c.operacion() == null || c.operacion().isBlank() ? "—" : c.operacion();
                default -> "";
            };
        }
    }

    private static final class EstadoCuotaRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable tabla, Object valor, boolean seleccionada,
                                                       boolean foco, int fila, int columna) {
            super.getTableCellRendererComponent(tabla, valor, seleccionada, false, fila, columna);
            setBorder(new EmptyBorder(0, 12, 0, 12));
            setFont(UiTheme.SMALL_BOLD);
            boolean pagado = valor != null && EstadoCuota.PAGADO.name().equals(valor.toString());
            setForeground(pagado ? UiTheme.SUCCESS : UiTheme.WARNING);
            return this;
        }
    }
}
