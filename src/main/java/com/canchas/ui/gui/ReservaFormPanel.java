package com.canchas.ui.gui;

import com.canchas.model.Cancha;
import com.canchas.model.Deporte;
import com.canchas.model.Reserva;
import com.canchas.model.Usuario;
import com.canchas.repository.DataAccessException;
import com.canchas.service.BusinessException;
import com.canchas.service.ResultadoReserva;
import com.canchas.service.SolicitudReserva;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Vista para crear una reserva: selección de deporte/cancha/horario, verificación de
 * disponibilidad, participantes (con el organizador incluido) y generación de cuotas.
 */
public final class ReservaFormPanel extends JPanel implements RefreshablePanel {

    private static final double[] DURACIONES = {0.5, 1.0, 1.5, 2.0, 2.5, 3.0, 3.5, 4.0};
    private static final String[] ETIQUETAS_DURACION = {"0.5 h", "1 h", "1.5 h", "2 h", "2.5 h", "3 h", "3.5 h", "4 h"};

    private final GuiContext context;

    private final JComboBox<Deporte> comboDeporte = new JComboBox<>();
    private final JComboBox<Cancha> comboCancha = new JComboBox<>();
    private final JTextField campoFecha = new JTextField();
    private final JComboBox<String> comboHora = new JComboBox<>(UiTheme.ETIQUETAS_HORAS);
    private final JComboBox<String> comboDuracion = new JComboBox<>(ETIQUETAS_DURACION);
    private final JTextField campoObservaciones = new JTextField();

    private final JLabel lblRegla = new JLabel(" ");
    private final JLabel lblHorarioFin = UiTheme.muted(" ");
    private final JLabel lblDisponibilidad = new JLabel(" ");
    private final JLabel lblEstimado = new JLabel(" ");
    private final JLabel lblConteo = new JLabel(" ");

    private final ParticipantesModel modeloParticipantes = new ParticipantesModel();
    private final JTable tablaParticipantes = new JTable(modeloParticipantes);

    private final JButton btnVerificar = UiTheme.secondaryButton("Verificar disponibilidad");
    private final JButton btnCrear = UiTheme.primaryButton("Crear reserva y generar cuotas");
    private final JButton btnNuevoParticipante = UiTheme.secondaryButton("Registrar participante");

    private boolean actualizando;

    public ReservaFormPanel(GuiContext context) {
        this.context = context;
        setOpaque(false);
        setLayout(new BorderLayout());
        construir();
        registrarEventos();
        campoFecha.setText(LocalDate.now().plusDays(1).format(UiTheme.FECHA));
        comboHora.setSelectedIndex(24);      // 18:00
        comboDuracion.setSelectedIndex(3);   // 2 h
        actualizarHorarioYEstimado();
    }

    // ========================================================================
    // CONSTRUCCIÓN
    // ========================================================================
    private void construir() {
        lblRegla.setFont(UiTheme.SMALL);
        lblRegla.setForeground(UiTheme.TEXT);
        lblDisponibilidad.setFont(UiTheme.SMALL_BOLD);
        lblDisponibilidad.setForeground(UiTheme.MUTED);
        lblEstimado.setFont(UiTheme.SMALL_BOLD);
        lblEstimado.setForeground(UiTheme.TEXT);
        lblConteo.setFont(UiTheme.SMALL_BOLD);
        lblConteo.setForeground(UiTheme.MUTED);

        JPanel contenido = new JPanel();
        contenido.setOpaque(false);
        contenido.setLayout(new BoxLayout(contenido, BoxLayout.Y_AXIS));
        contenido.add(construirTarjetaDatos());
        contenido.add(Box.createVerticalStrut(14));
        contenido.add(construirTarjetaParticipantes());
        contenido.add(Box.createVerticalStrut(14));
        contenido.add(construirPie());
        contenido.add(Box.createVerticalGlue());

        JScrollPane scroll = new JScrollPane(contenido);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        add(scroll, BorderLayout.CENTER);
    }

    private JPanel construirTarjetaDatos() {
        UiTheme.RoundedPanel tarjeta = UiTheme.card();
        tarjeta.setLayout(new BorderLayout(0, 14));
        tarjeta.setAlignmentX(Component.LEFT_ALIGNMENT);

        UiTheme.styleCombo(comboDeporte);
        UiTheme.styleCombo(comboCancha);
        UiTheme.styleCombo(comboHora);
        UiTheme.styleCombo(comboDuracion);
        UiTheme.styleField(campoFecha);
        UiTheme.styleField(campoObservaciones);

        comboDeporte.setRenderer(UiTheme.render((Deporte d) -> d == null ? ""
                : "%s · %s/hora · %d a %d participantes".formatted(
                        d.getNombre(), UiTheme.money(d.getTarifaHora()),
                        d.getMinParticipantes(), d.getMaxParticipantes())));
        comboCancha.setRenderer(UiTheme.render((Cancha c) -> c == null ? ""
                : c.getNombre() + (c.getUbicacion() == null || c.getUbicacion().isBlank()
                        ? "" : " · " + c.getUbicacion())));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        gbc.weighty = 0;
        gbc.insets = new Insets(0, 0, 12, 12);

        gbc.gridy = 0;
        gbc.gridx = 0;
        gbc.weightx = 0.32;
        form.add(UiTheme.fieldGroup("Deporte *", comboDeporte), gbc);
        gbc.gridx = 1;
        gbc.weightx = 0.30;
        form.add(UiTheme.fieldGroup("Cancha *", comboCancha), gbc);
        gbc.gridx = 2;
        gbc.weightx = 0.18;
        form.add(UiTheme.fieldGroup("Fecha * (AAAA-MM-DD)", campoFecha), gbc);
        gbc.gridx = 3;
        gbc.weightx = 0.10;
        form.add(UiTheme.fieldGroup("Hora inicio", comboHora), gbc);
        gbc.gridx = 4;
        gbc.weightx = 0.10;
        gbc.insets = new Insets(0, 0, 12, 0);
        form.add(UiTheme.fieldGroup("Duración", comboDuracion), gbc);

        gbc.gridy = 1;
        gbc.gridx = 0;
        gbc.gridwidth = 5;
        gbc.weightx = 1;
        gbc.insets = new Insets(0, 0, 10, 0);
        JPanel informacion = new JPanel();
        informacion.setOpaque(false);
        informacion.setLayout(new BoxLayout(informacion, BoxLayout.Y_AXIS));
        lblRegla.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblHorarioFin.setAlignmentX(Component.LEFT_ALIGNMENT);
        informacion.add(lblRegla);
        informacion.add(Box.createVerticalStrut(4));
        informacion.add(lblHorarioFin);
        form.add(informacion, gbc);

        gbc.gridy = 2;
        gbc.insets = new Insets(0, 0, 12, 0);
        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 0));
        acciones.setOpaque(false);
        acciones.add(btnVerificar);
        acciones.add(lblDisponibilidad);
        acciones.add(lblEstimado);
        form.add(acciones, gbc);

        gbc.gridy = 3;
        gbc.insets = new Insets(0, 0, 0, 0);
        form.add(UiTheme.fieldGroup("Observaciones (opcional)", campoObservaciones), gbc);

        tarjeta.add(UiTheme.cardHeader("Datos de la reserva",
                "Tarifas y límites de participantes leídos desde PostgreSQL."), BorderLayout.NORTH);
        tarjeta.add(form, BorderLayout.CENTER);
        return tarjeta;
    }

    private JPanel construirTarjetaParticipantes() {
        UiTheme.RoundedPanel tarjeta = UiTheme.card();
        tarjeta.setLayout(new BorderLayout(0, 12));
        tarjeta.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel cabecera = new JPanel(new BorderLayout());
        cabecera.setOpaque(false);
        cabecera.add(UiTheme.cardHeader("Participantes",
                "El organizador activo siempre participa y paga su cuota."), BorderLayout.WEST);
        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        derecha.setOpaque(false);
        derecha.add(lblConteo);
        derecha.add(btnNuevoParticipante);
        cabecera.add(derecha, BorderLayout.EAST);

        UiTheme.styleTable(tablaParticipantes);
        tablaParticipantes.getColumnModel().getColumn(0).setMaxWidth(72);
        tablaParticipantes.getColumnModel().getColumn(0).setPreferredWidth(64);
        tablaParticipantes.getColumnModel().getColumn(2).setMaxWidth(130);
        tablaParticipantes.getColumnModel().getColumn(3).setPreferredWidth(220);

        JScrollPane scrollTabla = UiTheme.scroll(tablaParticipantes);
        scrollTabla.setPreferredSize(new Dimension(100, 196));

        tarjeta.add(cabecera, BorderLayout.NORTH);
        tarjeta.add(scrollTabla, BorderLayout.CENTER);
        return tarjeta;
    }

    private JPanel construirPie() {
        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);
        pie.setAlignmentX(Component.LEFT_ALIGNMENT);
        pie.add(UiTheme.muted("Al crear la reserva se generan cuotas individuales y el organizador queda incluido."),
                BorderLayout.WEST);
        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        derecha.setOpaque(false);
        derecha.add(btnCrear);
        pie.add(derecha, BorderLayout.EAST);
        return pie;
    }

    // ========================================================================
    // EVENTOS Y CARGA
    // ========================================================================
    private void registrarEventos() {
        comboDeporte.addActionListener(e -> {
            if (actualizando) {
                return;
            }
            try {
                cargarCanchasDelDeporte();
                actualizarReglaYEstimado();
            } catch (DataAccessException ex) {
                context.showError("No se pudieron cargar las canchas: " + ex.getMessage());
            }
        });
        comboCancha.addActionListener(e -> actualizarReglaYEstimado());
        comboHora.addActionListener(e -> actualizarHorarioYEstimado());
        comboDuracion.addActionListener(e -> actualizarHorarioYEstimado());
        modeloParticipantes.addTableModelListener(e -> actualizarConteoYEstimado());
        btnVerificar.addActionListener(e -> verificarDisponibilidad());
        btnCrear.addActionListener(e -> crearReserva());
        btnNuevoParticipante.addActionListener(e -> registrarParticipante());
    }

    @Override
    public void onShown() {
        try {
            cargarDeportes();
            cargarUsuarios();
            btnCrear.setEnabled(context.activeOrganizer() != null);
            actualizarHorarioYEstimado();
        } catch (DataAccessException e) {
            context.showError("No se pudieron cargar los datos desde PostgreSQL: " + e.getMessage());
        }
    }

    private void cargarDeportes() {
        Long seleccion = comboDeporte.getSelectedItem() == null
                ? null : ((Deporte) comboDeporte.getSelectedItem()).getId();
        actualizando = true;
        try {
            comboDeporte.removeAllItems();
            for (Deporte deporte : context.services().catalogo.listarDeportesActivos()) {
                comboDeporte.addItem(deporte);
            }
            if (seleccion != null) {
                for (int i = 0; i < comboDeporte.getItemCount(); i++) {
                    if (comboDeporte.getItemAt(i).getId().equals(seleccion)) {
                        comboDeporte.setSelectedIndex(i);
                        break;
                    }
                }
            }
            if (comboDeporte.getSelectedIndex() < 0 && comboDeporte.getItemCount() > 0) {
                comboDeporte.setSelectedIndex(0);
            }
        } finally {
            actualizando = false;
        }
        cargarCanchasDelDeporte();
        actualizarReglaYEstimado();
    }

    private void cargarCanchasDelDeporte() {
        Deporte deporte = selectedDeporte();
        Cancha canchaSeleccionada = comboCancha.getSelectedItem() == null
                ? null : (Cancha) comboCancha.getSelectedItem();
        comboCancha.removeAllItems();
        if (deporte != null) {
            for (Cancha cancha : context.services().catalogo.listarCanchasDisponiblesPorDeporte(deporte.getId())) {
                comboCancha.addItem(cancha);
            }
            if (canchaSeleccionada != null) {
                for (int i = 0; i < comboCancha.getItemCount(); i++) {
                    if (comboCancha.getItemAt(i).getId().equals(canchaSeleccionada.getId())) {
                        comboCancha.setSelectedIndex(i);
                        break;
                    }
                }
            }
        }
        comboCancha.setEnabled(deporte != null && comboCancha.getItemCount() > 0);
    }

    private void cargarUsuarios() {
        Usuario organizador = context.activeOrganizer();
        List<Usuario> usuarios = context.services().catalogo.listarUsuariosActivos();
        modeloParticipantes.setUsuarios(usuarios, organizador == null ? null : organizador.getId());
    }

    public void setOrganizador(Usuario organizador) {
        btnCrear.setEnabled(organizador != null);
        if (organizador == null) {
            modeloParticipantes.setOrganizador(null);
            actualizarConteoYEstimado();
            return;
        }
        if (!modeloParticipantes.contiene(organizador.getId())) {
            try {
                modeloParticipantes.setUsuarios(
                        context.services().catalogo.listarUsuariosActivos(), organizador.getId());
            } catch (DataAccessException e) {
                context.showError("No se pudo actualizar la lista de usuarios: " + e.getMessage());
            }
        } else {
            modeloParticipantes.setOrganizador(organizador.getId());
        }
        actualizarConteoYEstimado();
    }

    // ========================================================================
    // CÁLCULOS Y ACCIONES
    // ========================================================================
    private void actualizarReglaYEstimado() {
        Deporte deporte = selectedDeporte();
        if (deporte == null) {
            lblRegla.setText("No hay deportes activos disponibles.");
        } else {
            lblRegla.setText("Tarifa: %s por hora · Participantes permitidos: %d a %d (incluye al organizador)"
                    .formatted(UiTheme.money(deporte.getTarifaHora()),
                            deporte.getMinParticipantes(), deporte.getMaxParticipantes()));
        }
        actualizarHorarioYEstimado();
    }

    private void actualizarHorarioYEstimado() {
        LocalTime inicio = horaInicio();
        LocalTime fin = horaFin();
        if (inicio == null || fin == null) {
            lblHorarioFin.setText(" ");
            return;
        }
        if (!fin.isAfter(inicio)) {
            lblHorarioFin.setText("Horario inválido: la hora de fin debe ser posterior a la de inicio.");
            lblHorarioFin.setForeground(UiTheme.DANGER);
            lblEstimado.setText(" ");
            return;
        }
        lblHorarioFin.setForeground(UiTheme.MUTED);
        BigDecimal horas = context.services().reservas.calcularHorasDuracion(inicio, fin);
        lblHorarioFin.setText("Termina a las %s · %s horas".formatted(UiTheme.hora(fin), UiTheme.horas(horas)));
        actualizarConteoYEstimado();
    }

    private void actualizarConteoYEstimado() {
        Deporte deporte = selectedDeporte();
        int seleccionados = modeloParticipantes.cantidadSeleccionados();
        if (deporte == null) {
            lblConteo.setText("Sin deporte seleccionado");
            lblEstimado.setText(" ");
            return;
        }
        lblConteo.setText("%d seleccionados · permitidos %d–%d".formatted(
                seleccionados, deporte.getMinParticipantes(), deporte.getMaxParticipantes()));
        lblConteo.setForeground(deporte.admiteCantidadParticipantes(seleccionados)
                ? (seleccionados == 0 ? UiTheme.MUTED : UiTheme.SUCCESS)
                : UiTheme.DANGER);

        LocalTime inicio = horaInicio();
        LocalTime fin = horaFin();
        if (inicio == null || fin == null || !fin.isAfter(inicio)) {
            lblEstimado.setText(" ");
            return;
        }
        try {
            BigDecimal total = context.services().reservas.calcularMontoTotal(deporte, inicio, fin);
            String porPersona = seleccionados > 0
                    ? " · ≈ " + UiTheme.money(total.divide(BigDecimal.valueOf(seleccionados), 2, RoundingMode.HALF_UP))
                      + " por persona"
                    : "";
            lblEstimado.setText("Monto estimado: " + UiTheme.money(total) + porPersona);
        } catch (RuntimeException e) {
            lblEstimado.setText(" ");
        }
    }

    private void verificarDisponibilidad() {
        try {
            Cancha cancha = selectedCancha();
            if (cancha == null) {
                throw new BusinessException("Seleccione una cancha para verificar disponibilidad.");
            }
            LocalDate fecha = leerFecha();
            LocalTime inicio = horaInicio();
            LocalTime fin = horaFin();
            if (fin == null || !fin.isAfter(inicio)) {
                throw new BusinessException("La hora de fin debe ser posterior a la hora de inicio.");
            }
            boolean libre = context.services().reservas.verificarDisponibilidad(cancha.getId(), fecha, inicio, fin);
            if (libre) {
                lblDisponibilidad.setText("● Disponible en ese horario");
                lblDisponibilidad.setForeground(UiTheme.SUCCESS);
                context.showSuccess("Horario disponible para " + cancha.getNombre() + ".");
            } else {
                lblDisponibilidad.setText("● No disponible: cancha ocupada o inactiva");
                lblDisponibilidad.setForeground(UiTheme.DANGER);
                context.showError("La cancha " + cancha.getNombre()
                        + " no está disponible el " + fecha + " de " + inicio + " a " + fin + ".");
            }
        } catch (BusinessException e) {
            lblDisponibilidad.setText("● " + e.getMessage());
            lblDisponibilidad.setForeground(UiTheme.DANGER);
            context.showError(e.getMessage());
        } catch (DataAccessException e) {
            lblDisponibilidad.setText("● Error de base de datos");
            lblDisponibilidad.setForeground(UiTheme.DANGER);
            context.showError("No se pudo verificar la disponibilidad: " + e.getMessage());
        }
    }

    private void crearReserva() {
        try {
            Usuario organizador = context.activeOrganizer();
            if (organizador == null) {
                throw new BusinessException("Seleccione un organizador activo en la parte superior.");
            }
            Deporte deporte = selectedDeporte();
            if (deporte == null) {
                throw new BusinessException("Seleccione un deporte.");
            }
            Cancha cancha = selectedCancha();
            if (cancha == null) {
                throw new BusinessException("Seleccione una cancha.");
            }
            LocalDate fecha = leerFecha();
            LocalTime inicio = horaInicio();
            LocalTime fin = horaFin();
            if (fin == null || !fin.isAfter(inicio)) {
                throw new BusinessException("La hora de fin debe ser posterior a la hora de inicio.");
            }
            int total = modeloParticipantes.cantidadSeleccionados();
            if (!deporte.admiteCantidadParticipantes(total)) {
                throw new BusinessException(
                        "El deporte %s requiere entre %d y %d participantes (incluido el organizador). Seleccionó %d."
                                .formatted(deporte.getNombre(), deporte.getMinParticipantes(),
                                        deporte.getMaxParticipantes(), total));
            }

            List<Long> invitados = modeloParticipantes.seleccionadosExcepto(organizador.getId());
            String observaciones = campoObservaciones.getText().trim();
            SolicitudReserva solicitud = new SolicitudReserva(
                    cancha.getId(), organizador.getId(), fecha, inicio, fin,
                    invitados, observaciones.isBlank() ? null : observaciones);

            ResultadoReserva resultado = context.services().reservas.crearReserva(solicitud);
            Reserva reserva = resultado.reserva();
            BigDecimal cuota = resultado.cuotas().isEmpty()
                    ? BigDecimal.ZERO : resultado.cuotas().get(0).getMontoCuota();

            String mensaje = """
                    Reserva #%d creada correctamente.

                    Total: %s (%s/hora × %s h)
                    Cuotas: %d × %s
                    Estado: %s"""
                    .formatted(reserva.getId(), UiTheme.money(reserva.getMontoTotal()),
                            UiTheme.money(deporte.getTarifaHora()), UiTheme.horas(reserva.getHorasDuracion()),
                            resultado.cuotas().size(), UiTheme.money(cuota), reserva.getEstado());
            JOptionPane.showMessageDialog(this, mensaje, "Reserva creada", JOptionPane.INFORMATION_MESSAGE);

            limpiarFormulario();
            context.reservationCreated(reserva.getId());
        } catch (BusinessException e) {
            context.showError(e.getMessage());
            JOptionPane.showMessageDialog(this, e.getMessage(),
                    "No se pudo crear la reserva", JOptionPane.WARNING_MESSAGE);
        } catch (DataAccessException e) {
            context.showError("Error de base de datos al crear la reserva: " + e.getMessage());
            JOptionPane.showMessageDialog(this,
                    "No se pudo guardar la reserva en PostgreSQL.\n" + e.getMessage(),
                    "Error de conexión", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void registrarParticipante() {
        Usuario nuevo = UsuarioDialog.show(this, context.services().catalogo);
        if (nuevo == null) {
            return;
        }
        context.refreshOrganizers(null);
        modeloParticipantes.agregarUsuarioSeleccionado(nuevo);
        context.showSuccess("Usuario \"" + nuevo.getNombreCompleto() + "\" registrado y agregado a la reserva.");
    }

    private void limpiarFormulario() {
        campoFecha.setText(LocalDate.now().plusDays(1).format(UiTheme.FECHA));
        comboHora.setSelectedIndex(24);
        comboDuracion.setSelectedIndex(3);
        campoObservaciones.setText("");
        modeloParticipantes.resetSeleccion();
        lblDisponibilidad.setText(" ");
        lblDisponibilidad.setForeground(UiTheme.MUTED);
        actualizarHorarioYEstimado();
    }

    private Deporte selectedDeporte() {
        return comboDeporte.getSelectedItem() == null ? null : (Deporte) comboDeporte.getSelectedItem();
    }

    private Cancha selectedCancha() {
        return comboCancha.getSelectedItem() == null ? null : (Cancha) comboCancha.getSelectedItem();
    }

    private LocalTime horaInicio() {
        int indice = comboHora.getSelectedIndex();
        return indice < 0 ? null : UiTheme.HORAS_MEDIA[indice];
    }

    private LocalTime horaFin() {
        LocalTime inicio = horaInicio();
        int indice = comboDuracion.getSelectedIndex();
        if (inicio == null || indice < 0) {
            return null;
        }
        return inicio.plusMinutes(Math.round(DURACIONES[indice] * 60));
    }

    private LocalDate leerFecha() {
        try {
            return LocalDate.parse(campoFecha.getText().trim());
        } catch (DateTimeParseException e) {
            throw new BusinessException("La fecha no es válida. Use el formato AAAA-MM-DD (ejemplo: 2026-12-10).");
        }
    }

    // ========================================================================
    // MODELO DE PARTICIPANTES
    // ========================================================================
    private static final class ParticipantesModel extends AbstractTableModel {

        private static final String[] COLUMNAS = {"Incluir", "Participante", "Documento", "Email"};

        private final List<Usuario> usuarios = new ArrayList<>();
        private final Map<Long, Boolean> marcados = new HashMap<>();
        private Long organizadorId;

        void setUsuarios(List<Usuario> lista, Long orgId) {
            usuarios.clear();
            marcados.clear();
            usuarios.addAll(lista);
            organizadorId = orgId;
            for (Usuario usuario : usuarios) {
                marcados.put(usuario.getId(), usuario.getId().equals(orgId));
            }
            fireTableDataChanged();
        }

        void setOrganizador(Long orgId) {
            if (organizadorId != null) {
                marcados.put(organizadorId, false);
            }
            organizadorId = orgId;
            if (orgId != null) {
                marcados.put(orgId, true);
            }
            fireTableDataChanged();
        }

        void agregarUsuarioSeleccionado(Usuario usuario) {
            if (!contiene(usuario.getId())) {
                usuarios.add(usuario);
            }
            marcados.put(usuario.getId(), true);
            fireTableDataChanged();
        }

        void resetSeleccion() {
            for (Usuario usuario : usuarios) {
                marcados.put(usuario.getId(), usuario.getId().equals(organizadorId));
            }
            fireTableDataChanged();
        }

        boolean contiene(Long id) {
            return usuarios.stream().anyMatch(u -> u.getId().equals(id));
        }

        int cantidadSeleccionados() {
            int total = 0;
            for (Usuario usuario : usuarios) {
                if (Boolean.TRUE.equals(marcados.get(usuario.getId()))) {
                    total++;
                }
            }
            return total;
        }

        List<Long> seleccionadosExcepto(Long excluido) {
            List<Long> ids = new ArrayList<>();
            for (Usuario usuario : usuarios) {
                if (!usuario.getId().equals(excluido)
                        && Boolean.TRUE.equals(marcados.get(usuario.getId()))) {
                    ids.add(usuario.getId());
                }
            }
            return ids;
        }

        boolean esOrganizador(int fila) {
            return organizadorId != null && usuarios.get(fila).getId().equals(organizadorId);
        }

        @Override
        public int getRowCount() {
            return usuarios.size();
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
        public Class<?> getColumnClass(int columna) {
            return columna == 0 ? Boolean.class : String.class;
        }

        @Override
        public boolean isCellEditable(int fila, int columna) {
            return columna == 0 && !esOrganizador(fila);
        }

        @Override
        public Object getValueAt(int fila, int columna) {
            Usuario usuario = usuarios.get(fila);
            return switch (columna) {
                case 0 -> Boolean.TRUE.equals(marcados.get(usuario.getId()));
                case 1 -> usuario.getNombreCompleto() + (esOrganizador(fila) ? "  (organizador)" : "");
                case 2 -> usuario.getDocumento();
                case 3 -> usuario.getEmail();
                default -> "";
            };
        }

        @Override
        public void setValueAt(Object valor, int fila, int columna) {
            if (columna != 0 || esOrganizador(fila)) {
                return;
            }
            marcados.put(usuarios.get(fila).getId(), Boolean.TRUE.equals(valor));
            fireTableCellUpdated(fila, columna);
        }
    }
}
