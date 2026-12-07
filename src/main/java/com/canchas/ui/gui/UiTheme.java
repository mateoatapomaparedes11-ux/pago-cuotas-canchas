package com.canchas.ui.gui;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.MatteBorder;
import javax.swing.plaf.basic.BasicProgressBarUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableModel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Tema visual compartido de la interfaz Swing: paleta, tipografías, botones planos,
 * tarjetas redondeadas, tablas y formateo de valores.
 */
public final class UiTheme {

    public static final Color BG = new Color(0xF5, 0xF7, 0xFA);
    public static final Color CARD = Color.WHITE;
    public static final Color BORDER = new Color(0xE4, 0xE7, 0xEC);
    public static final Color TEXT = new Color(0x1D, 0x29, 0x39);
    public static final Color MUTED = new Color(0x66, 0x70, 0x85);
    public static final Color ACCENT = new Color(0x25, 0x63, 0xEB);
    public static final Color ACCENT_DARK = new Color(0x1D, 0x4E, 0xD8);
    public static final Color ACCENT_SOFT = new Color(0xEE, 0xF4, 0xFF);
    public static final Color SUCCESS = new Color(0x0B, 0x7A, 0x5B);
    public static final Color SUCCESS_SOFT = new Color(0xE8, 0xF7, 0xF1);
    public static final Color DANGER = new Color(0xC0, 0x36, 0x2B);
    public static final Color DANGER_SOFT = new Color(0xFD, 0xEE, 0xEC);
    public static final Color WARNING = new Color(0xA8, 0x5A, 0x00);
    public static final Color WARNING_SOFT = new Color(0xFF, 0xF6, 0xE5);
    public static final Color NAV_HOVER = new Color(0xF2, 0xF4, 0xF7);

    public static final Font BASE = new Font("Segoe UI", Font.PLAIN, 14);
    public static final Font BASE_BOLD = new Font("Segoe UI", Font.BOLD, 14);
    public static final Font SMALL = new Font("Segoe UI", Font.PLAIN, 12);
    public static final Font SMALL_BOLD = new Font("Segoe UI", Font.BOLD, 12);
    public static final Font H2 = new Font("Segoe UI", Font.BOLD, 17);
    public static final Font H1 = new Font("Segoe UI", Font.BOLD, 24);
    public static final Font NUMBER = new Font("Segoe UI", Font.BOLD, 20);

    public static final DateTimeFormatter FECHA = DateTimeFormatter.ISO_LOCAL_DATE;
    public static final DateTimeFormatter FECHA_LARGA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    public static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    public static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final DecimalFormat MONEDA =
            new DecimalFormat("#,##0.00", new DecimalFormatSymbols(Locale.US));

    public static final LocalTime[] HORAS_MEDIA = crearHorasMedia();
    public static final String[] ETIQUETAS_HORAS = crearEtiquetasHoras();

    private UiTheme() {
    }

    // ========================================================================
    // FORMATOS
    // ========================================================================
    public static String money(BigDecimal valor) {
        BigDecimal v = valor == null ? BigDecimal.ZERO : valor;
        return "S/ " + MONEDA.format(v.setScale(2, RoundingMode.HALF_UP));
    }

    public static String horas(BigDecimal valor) {
        if (valor == null) {
            return "0";
        }
        return valor.stripTrailingZeros().toPlainString();
    }

    public static String hora(LocalTime hora) {
        return hora == null ? "—" : HORA.format(hora);
    }

    // ========================================================================
    // ETIQUETAS
    // ========================================================================
    public static JLabel h1(String texto) {
        JLabel label = new JLabel(texto);
        label.setFont(H1);
        label.setForeground(TEXT);
        return label;
    }

    public static JLabel h2(String texto) {
        JLabel label = new JLabel(texto);
        label.setFont(H2);
        label.setForeground(TEXT);
        return label;
    }

    public static JLabel text(String texto) {
        JLabel label = new JLabel(texto);
        label.setFont(BASE);
        label.setForeground(TEXT);
        return label;
    }

    public static JLabel muted(String texto) {
        JLabel label = new JLabel(texto);
        label.setFont(SMALL);
        label.setForeground(MUTED);
        return label;
    }

    public static JLabel fieldLabel(String texto) {
        JLabel label = new JLabel(texto);
        label.setFont(SMALL_BOLD);
        label.setForeground(MUTED);
        label.setBorder(new EmptyBorder(0, 0, 6, 0));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    // ========================================================================
    // CONTENEDORES
    // ========================================================================
    public static RoundedPanel card() {
        return card(18);
    }

    public static RoundedPanel card(int padding) {
        RoundedPanel panel = new RoundedPanel(14, CARD, BORDER);
        panel.setBorder(new EmptyBorder(padding, padding, padding, padding));
        panel.setLayout(new java.awt.BorderLayout());
        return panel;
    }

    /** Cabecera de tarjeta con título y subtítulo opcional. */
    public static JPanel cardHeader(String titulo, String subtitulo) {
        JPanel panel = new JPanel();
        panel.setLayout(new javax.swing.BoxLayout(panel, javax.swing.BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        JLabel t = h2(titulo);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(t);
        if (subtitulo != null && !subtitulo.isBlank()) {
            JLabel s = muted(subtitulo);
            s.setAlignmentX(Component.LEFT_ALIGNMENT);
            s.setBorder(new EmptyBorder(4, 0, 0, 0));
            panel.add(s);
        }
        return panel;
    }

    public static JPanel fieldGroup(String etiqueta, JComponent campo) {
        JPanel panel = new JPanel();
        panel.setLayout(new javax.swing.BoxLayout(panel, javax.swing.BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        panel.add(fieldLabel(etiqueta));
        campo.setAlignmentX(Component.LEFT_ALIGNMENT);
        campo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        panel.add(campo);
        return panel;
    }

    public static JPanel row(int gap, Component... componentes) {
        JPanel panel = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, gap, 0));
        panel.setOpaque(false);
        for (Component c : componentes) {
            panel.add(c);
        }
        return panel;
    }

    // ========================================================================
    // CAMPOS
    // ========================================================================
    public static void styleField(JTextField campo) {
        campo.setFont(BASE);
        campo.setForeground(TEXT);
        campo.setBackground(CARD);
        campo.setCaretColor(ACCENT);
        campo.setBorder(new CompoundBorder(new LineBorder(BORDER, 1, true), new EmptyBorder(8, 10, 8, 10)));
    }

    public static void styleCombo(JComboBox<?> combo) {
        combo.setFont(BASE);
        combo.setForeground(TEXT);
        combo.setBackground(CARD);
        combo.setMaximumRowCount(12);
        combo.setBorder(new CompoundBorder(new LineBorder(BORDER, 1, true), new EmptyBorder(3, 8, 3, 2)));
    }

    public static <T> ListCellRenderer<? super T> render(Function<T, String> mapper) {
        return new javax.swing.DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(javax.swing.JList<?> list, Object value,
                                                          int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                @SuppressWarnings("unchecked")
                T typed = (T) value;
                setText(typed == null ? "" : mapper.apply(typed));
                setFont(BASE);
                setBorder(new EmptyBorder(6, 10, 6, 10));
                if (!isSelected) {
                    setForeground(TEXT);
                    setBackground(CARD);
                }
                return this;
            }
        };
    }

    // ========================================================================
    // BOTONES
    // ========================================================================
    public static RoundedButton primaryButton(String texto) {
        return new RoundedButton(texto, ACCENT, ACCENT_DARK, Color.WHITE, null);
    }

    public static RoundedButton secondaryButton(String texto) {
        return new RoundedButton(texto, CARD, new Color(0xF3, 0xF5, 0xF8), TEXT, BORDER);
    }

    // ========================================================================
    // TABLAS
    // ========================================================================
    public static void styleTable(JTable tabla) {
        tabla.setFont(BASE);
        tabla.setForeground(TEXT);
        tabla.setBackground(CARD);
        tabla.setRowHeight(36);
        tabla.setShowGrid(false);
        tabla.setIntercellSpacing(new Dimension(0, 0));
        tabla.setSelectionBackground(ACCENT_SOFT);
        tabla.setSelectionForeground(TEXT);
        tabla.setFillsViewportHeight(true);
        tabla.setAutoCreateRowSorter(false);
        tabla.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        tabla.setDefaultRenderer(Object.class, new CellRenderer());

        JTableHeader header = tabla.getTableHeader();
        header.setFont(SMALL_BOLD);
        header.setForeground(MUTED);
        header.setBackground(CARD);
        header.setPreferredSize(new Dimension(10, 34));
        header.setReorderingAllowed(false);
        header.setDefaultRenderer(new HeaderRenderer());
    }

    public static JScrollPane scroll(JComponent vista) {
        JScrollPane scroll = new JScrollPane(vista);
        scroll.setBorder(new LineBorder(BORDER, 1, true));
        scroll.setBackground(CARD);
        scroll.getViewport().setBackground(CARD);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        return scroll;
    }

    public static JProgressBar progressBar() {
        JProgressBar barra = new JProgressBar(0, 100);
        barra.setStringPainted(false);
        barra.setBorderPainted(false);
        barra.setForeground(ACCENT);
        barra.setPreferredSize(new Dimension(100, 8));
        barra.setMaximumSize(new Dimension(Integer.MAX_VALUE, 8));
        barra.setUI(new BasicProgressBarUI() {
            @Override
            protected void paintDeterminate(Graphics g, JComponent c) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int ancho = c.getWidth();
                int alto = c.getHeight();
                g2.setColor(new Color(0xE9, 0xED, 0xF3));
                g2.fillRoundRect(0, 0, ancho, alto, alto, alto);
                int relleno = (int) Math.round(ancho * ((JProgressBar) c).getPercentComplete());
                if (relleno > 0) {
                    g2.setColor(c.getForeground());
                    g2.fillRoundRect(0, 0, Math.max(alto, relleno), alto, alto, alto);
                }
                g2.dispose();
            }
        });
        return barra;
    }

    // ========================================================================
    // DEFAULTS GLOBALES
    // ========================================================================
    public static void installDefaults() {
        UIManager.put("Label.font", BASE);
        UIManager.put("Button.font", BASE);
        UIManager.put("TextField.font", BASE);
        UIManager.put("PasswordField.font", BASE);
        UIManager.put("ComboBox.font", BASE);
        UIManager.put("Table.font", BASE);
        UIManager.put("TableHeader.font", SMALL_BOLD);
        UIManager.put("OptionPane.messageFont", BASE);
        UIManager.put("OptionPane.buttonFont", BASE);
        UIManager.put("ToolTip.font", SMALL);
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ProgressBar.foreground", ACCENT);
        UIManager.put("Panel.background", BG);
    }

    // ========================================================================
    // COMPONENTES PERSONALIZADOS
    // ========================================================================
    public static class RoundedPanel extends JPanel {
        private final int arco;
        private final Color fondo;
        private final Color borde;

        public RoundedPanel(int arco, Color fondo, Color borde) {
            this.arco = arco;
            this.fondo = fondo;
            this.borde = borde;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fondo);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arco, arco);
            if (borde != null) {
                g2.setColor(borde);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arco, arco);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static class RoundedButton extends JButton {
        private final Color base;
        private final Color hover;
        private final Color borde;

        private RoundedButton(String texto, Color base, Color hover, Color textoColor, Color borde) {
            super(texto);
            this.base = base;
            this.hover = hover;
            this.borde = borde;
            setForeground(textoColor);
            setFont(BASE_BOLD);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(10, 18, 10, 18));
            setRolloverEnabled(true);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fondo;
            if (!isEnabled()) {
                fondo = new Color(0xEC, 0xEE, 0xF2);
            } else if (getModel().isPressed()) {
                fondo = oscurecer(base);
            } else if (getModel().isRollover()) {
                fondo = hover;
            } else {
                fondo = base;
            }
            g2.setColor(fondo);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            if (borde != null) {
                g2.setColor(borde);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static class NavButton extends JButton {
        private boolean activo;

        public NavButton(String texto) {
            super(texto);
            setHorizontalAlignment(LEFT);
            setFont(BASE);
            setForeground(TEXT);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(11, 16, 11, 16));
            setRolloverEnabled(true);
        }

        public void setActivo(boolean activo) {
            this.activo = activo;
            setFont(activo ? BASE_BOLD : BASE);
            setForeground(activo ? ACCENT : TEXT);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (activo || getModel().isRollover()) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(activo ? ACCENT_SOFT : NAV_HOVER);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    public static class Pill extends JLabel {
        private Color fondo;

        public Pill(String texto, Color textoColor, Color fondo) {
            super(texto);
            this.fondo = fondo;
            setForeground(textoColor);
            setFont(SMALL_BOLD);
            setOpaque(false);
            setHorizontalAlignment(CENTER);
            setBorder(new EmptyBorder(5, 10, 5, 10));
        }

        public void setColores(Color textoColor, Color fondo) {
            setForeground(textoColor);
            this.fondo = fondo;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fondo);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static class CellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable tabla, Object valor, boolean seleccionada,
                                                       boolean foco, int fila, int columna) {
            super.getTableCellRendererComponent(tabla, valor, seleccionada, false, fila, columna);
            setBorder(new EmptyBorder(0, 12, 0, 12));
            setFont(BASE);
            if (!seleccionada) {
                setForeground(TEXT);
            }
            return this;
        }
    }

    private static class HeaderRenderer extends DefaultTableCellRenderer {
        private final Border bordeTabla = new MatteBorder(0, 0, 1, 0, BORDER);

        @Override
        public Component getTableCellRendererComponent(JTable tabla, Object valor, boolean seleccionada,
                                                       boolean foco, int fila, int columna) {
            super.getTableCellRendererComponent(tabla, valor, false, false, fila, columna);
            setOpaque(true);
            setBackground(CARD);
            setForeground(MUTED);
            setFont(SMALL_BOLD);
            setBorder(new CompoundBorder(bordeTabla, new EmptyBorder(0, 12, 0, 12)));
            setHorizontalAlignment(LEFT);
            return this;
        }
    }

    private static Color oscurecer(Color color) {
        return new Color(
                Math.max(0, (int) (color.getRed() * 0.86)),
                Math.max(0, (int) (color.getGreen() * 0.86)),
                Math.max(0, (int) (color.getBlue() * 0.86)));
    }

    private static LocalTime[] crearHorasMedia() {
        List<LocalTime> horas = new ArrayList<>();
        LocalTime hora = LocalTime.of(6, 0);
        while (!hora.isAfter(LocalTime.of(22, 30))) {
            horas.add(hora);
            hora = hora.plusMinutes(30);
        }
        return horas.toArray(LocalTime[]::new);
    }

    private static String[] crearEtiquetasHoras() {
        String[] etiquetas = new String[HORAS_MEDIA.length];
        for (int i = 0; i < HORAS_MEDIA.length; i++) {
            etiquetas[i] = HORA.format(HORAS_MEDIA[i]);
        }
        return etiquetas;
    }
}
