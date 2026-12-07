package com.canchas.ui;

import com.canchas.config.DatabaseConfig;
import com.canchas.model.Cancha;
import com.canchas.model.Deporte;
import com.canchas.model.MedioPago;
import com.canchas.model.Reserva;
import com.canchas.model.Usuario;
import com.canchas.repository.CanchaRepository;
import com.canchas.repository.CuotaPagoRepository;
import com.canchas.repository.DataAccessException;
import com.canchas.repository.DeporteRepository;
import com.canchas.repository.ReservaRepository;
import com.canchas.repository.UsuarioRepository;
import com.canchas.service.BusinessException;
import com.canchas.service.CatalogoService;
import com.canchas.service.CuotaPagoService;
import com.canchas.service.DetalleCuotaParticipante;
import com.canchas.service.ReservaService;
import com.canchas.service.ResultadoReserva;
import com.canchas.service.ResumenPagosReserva;
import com.canchas.service.SolicitudReserva;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;

/**
 * Aplicación interactiva por consola del sistema de pago de cuotas para reservas de canchas.
 *
 * <p>El menú recorre los 8 pasos del flujo del Trabajo Final:
 * <ol>
 *     <li>Usuarios registrados (registro del organizador).</li>
 *     <li>Catálogo de deportes con tarifa por hora y límites de participantes leídos desde BD.</li>
 *     <li>Canchas disponibles.</li>
 *     <li>Verificación de disponibilidad de horario (sin cruces).</li>
 *     <li>Creación de la reserva y generación de cuotas por participante.</li>
 *     <li>Consulta de las cuotas generadas.</li>
 *     <li>Registro de pago simulado por participante.</li>
 *     <li>Estado consolidado de pagos y confirmación automática de la reserva.</li>
 * </ol>
 */
public class Main {

    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final String LINEA = "  " + "-".repeat(78);

    private final Scanner scanner;
    private final DatabaseConfig databaseConfig;
    private final CatalogoService catalogoService;
    private final ReservaService reservaService;
    private final CuotaPagoService cuotaPagoService;
    private final DecimalFormat formatoMoneda;

    public Main(DatabaseConfig databaseConfig, Scanner scanner) {
        this.databaseConfig = databaseConfig;
        this.scanner = scanner;
        this.formatoMoneda = new DecimalFormat("#,##0.00", new DecimalFormatSymbols(Locale.US));

        DeporteRepository deporteRepository = new DeporteRepository(databaseConfig);
        CanchaRepository canchaRepository = new CanchaRepository(databaseConfig);
        UsuarioRepository usuarioRepository = new UsuarioRepository(databaseConfig);
        ReservaRepository reservaRepository = new ReservaRepository(databaseConfig);
        CuotaPagoRepository cuotaPagoRepository = new CuotaPagoRepository(databaseConfig);

        this.catalogoService = new CatalogoService(databaseConfig, deporteRepository, canchaRepository, usuarioRepository);
        this.reservaService = new ReservaService(databaseConfig, deporteRepository, canchaRepository,
                usuarioRepository, reservaRepository, cuotaPagoRepository);
        this.cuotaPagoService = new CuotaPagoService(databaseConfig, cuotaPagoRepository, reservaRepository,
                canchaRepository, deporteRepository, usuarioRepository);
    }

    public static void main(String[] args) {
        DatabaseConfig config = DatabaseConfig.fromEnvironment();
        imprimirEncabezado(config);

        java.util.Optional<String> errorConexion = config.diagnosticarConexion(5);
        if (errorConexion.isPresent()) {
            System.out.println("  [ERROR] No fue posible conectar con PostgreSQL.");
            System.out.println("  Detalle: " + errorConexion.get());
            System.out.println("  URL actual: " + config.getUrl());
            System.out.println("  Configure db.properties, las variables DB_HOST/DB_PORT/DB_NAME/DB_USER/DB_PASSWORD");
            System.out.println("  o abra la GUI una vez para guardar sus credenciales locales.");
            return;
        }
        System.out.println("  [OK] Conexión establecida con " + config.getUrl());

        try {
            new Main(config, new Scanner(System.in)).ejecutar();
        } catch (FinDeEntrada ignored) {
            System.out.println("\n  Fin de la entrada. Aplicación cerrada.");
        }
    }

    private void ejecutar() {
        boolean salir = false;
        while (!salir) {
            imprimirMenu();
            String opcion = leerTexto("  Opción: ");
            try {
                switch (opcion) {
                    case "1" -> paso1Usuarios();
                    case "2" -> paso2Deportes();
                    case "3" -> paso3Canchas();
                    case "4" -> paso4Disponibilidad();
                    case "5" -> paso5CrearReserva();
                    case "6" -> paso6Cuotas();
                    case "7" -> paso7RegistrarPago();
                    case "8" -> paso8EstadoPagos();
                    case "0" -> salir = true;
                    default -> System.out.println("  Opción no válida. Use 0 a 8.");
                }
            } catch (FinDeEntrada e) {
                throw e;
            } catch (BusinessException e) {
                System.out.println("\n  [Regla de negocio] " + e.getMessage());
            } catch (DataAccessException e) {
                System.out.println("\n  [Error de base de datos] " + e.getMessage());
            } catch (RuntimeException e) {
                System.out.println("\n  [Error inesperado] " + e.getMessage());
            }
            if (!salir) {
                leerTexto("\n  Presione ENTER para continuar...");
            }
        }
        System.out.println("\n  Hasta luego. Sistema cerrado.");
    }

    // ========================================================================
    // PASO 1: USUARIOS
    // ========================================================================
    private void paso1Usuarios() {
        titulo("PASO 1 de 8 - Usuarios registrados (organizadores y participantes)");
        List<Usuario> usuarios = catalogoService.listarUsuariosActivos();
        if (usuarios.isEmpty()) {
            System.out.println("  No hay usuarios activos registrados.");
        } else {
            System.out.printf("  %-5s %-25s %-12s %-30s%n", "ID", "NOMBRE", "DOCUMENTO", "EMAIL");
            for (Usuario u : usuarios) {
                System.out.printf("  %-5d %-25s %-12s %-30s%n",
                        u.getId(), u.getNombreCompleto(), u.getDocumento(), u.getEmail());
            }
        }
        String respuesta = leerTexto("\n  ¿Desea registrar un nuevo usuario? (s/N): ");
        if (respuesta.equalsIgnoreCase("s")) {
            String nombre = leerTexto("  Nombre completo: ");
            String email = leerTexto("  Email: ");
            String telefono = leerTexto("  Teléfono (opcional): ");
            String documento = leerTexto("  Documento: ");
            Usuario creado = catalogoService.registrarUsuario(nombre, email,
                    telefono.isBlank() ? null : telefono, documento);
            System.out.println("\n  Usuario registrado con ID " + creado.getId() + ": " + creado.getNombreCompleto());
        }
    }

    // ========================================================================
    // PASO 2: DEPORTES (TARIFAS Y LÍMITES DESDE BD)
    // ========================================================================
    private void paso2Deportes() {
        titulo("PASO 2 de 8 - Deportes: tarifa por hora y límites (leídos desde la BD)");
        List<Deporte> deportes = catalogoService.listarDeportesActivos();
        if (deportes.isEmpty()) {
            System.out.println("  No hay deportes activos.");
            return;
        }
        System.out.printf("  %-5s %-12s %-14s %-18s%n", "ID", "DEPORTE", "TARIFA/HORA", "PARTICIPANTES");
        for (Deporte d : deportes) {
            System.out.printf("  %-5d %-12s %-14s %d a %d%n",
                    d.getId(), d.getNombre(), moneda(d.getTarifaHora()),
                    d.getMinParticipantes(), d.getMaxParticipantes());
        }
        System.out.println("\n  Nota: el organizador cuenta como un participante más.");
    }

    // ========================================================================
    // PASO 3: CANCHAS DISPONIBLES
    // ========================================================================
    private void paso3Canchas() {
        titulo("PASO 3 de 8 - Canchas disponibles");
        List<Cancha> canchas = catalogoService.listarCanchasDisponibles();
        if (canchas.isEmpty()) {
            System.out.println("  No hay canchas disponibles.");
            return;
        }
        Map<Long, String> nombresDeporte = nombresDeDeportes();
        System.out.printf("  %-5s %-28s %-12s %-30s%n", "ID", "CANCHA", "DEPORTE", "UBICACIÓN");
        for (Cancha c : canchas) {
            System.out.printf("  %-5d %-28s %-12s %-30s%n",
                    c.getId(), c.getNombre(),
                    nombresDeporte.getOrDefault(c.getDeporteId(), "?"),
                    c.getUbicacion() == null ? "-" : c.getUbicacion());
        }
    }

    // ========================================================================
    // PASO 4: DISPONIBILIDAD DE HORARIO
    // ========================================================================
    private void paso4Disponibilidad() {
        titulo("PASO 4 de 8 - Verificar disponibilidad de una cancha");
        long canchaId = leerLong("  ID de la cancha: ");
        Cancha cancha = catalogoService.buscarCanchaPorId(canchaId)
                .orElseThrow(() -> new BusinessException("No existe la cancha con id=" + canchaId));
        Deporte deporte = catalogoService.buscarDeportePorId(cancha.getDeporteId())
                .orElseThrow(() -> new BusinessException("La cancha no tiene un deporte válido asociado"));

        System.out.println("  Cancha: " + cancha.getNombre() + " (" + deporte.getNombre() + ")");
        System.out.println("  Tarifa desde BD: " + moneda(deporte.getTarifaHora()) + " por hora");
        LocalDate fecha = leerFecha("  Fecha (yyyy-MM-dd, ENTER = mañana): ", LocalDate.now().plusDays(1));
        LocalTime inicio = leerHora("  Hora de inicio (HH:mm): ");
        LocalTime fin = leerHora("  Hora de fin (HH:mm): ");

        boolean disponible = reservaService.verificarDisponibilidad(canchaId, fecha, inicio, fin);
        BigDecimal horas = reservaService.calcularHorasDuracion(inicio, fin);
        BigDecimal total = reservaService.calcularMontoTotal(deporte, inicio, fin);

        System.out.println(LINEA);
        if (disponible) {
            System.out.println("  RESULTADO: DISPONIBLE el " + fecha + " de " + inicio + " a " + fin);
            System.out.println("  Horas: " + escala2(horas) + "  |  Monto estimado: " + moneda(total));
            System.out.println("  Límite: " + deporte.getMinParticipantes() + " a "
                    + deporte.getMaxParticipantes() + " participantes (incluye organizador)");
        } else {
            System.out.println("  RESULTADO: NO DISPONIBLE (cancha ocupada, en mantenimiento o inactiva).");
        }
    }

    // ========================================================================
    // PASO 5: CREAR RESERVA Y GENERAR CUOTAS
    // ========================================================================
    private void paso5CrearReserva() {
        titulo("PASO 5 de 8 - Crear reserva y generar cuotas por participante");
        List<Cancha> canchas = catalogoService.listarCanchasDisponibles();
        if (canchas.isEmpty()) {
            System.out.println("  No hay canchas disponibles para reservar.");
            return;
        }
        Map<Long, String> nombresDeporte = nombresDeDeportes();
        System.out.println("  Canchas disponibles: ID | nombre (deporte)");
        for (Cancha c : canchas) {
            System.out.println("    " + c.getId() + " | " + c.getNombre()
                    + " (" + nombresDeporte.getOrDefault(c.getDeporteId(), "?") + ")");
        }

        long canchaId = leerLong("  ID de la cancha: ");
        Cancha cancha = catalogoService.buscarCanchaPorId(canchaId)
                .orElseThrow(() -> new BusinessException("No existe la cancha con id=" + canchaId));
        Deporte deporte = catalogoService.buscarDeportePorId(cancha.getDeporteId())
                .orElseThrow(() -> new BusinessException("La cancha no tiene un deporte válido asociado"));
        System.out.println("  Deporte: " + deporte.getNombre() + " | Tarifa: " + moneda(deporte.getTarifaHora())
                + "/hora | Participantes: " + deporte.getMinParticipantes() + " a "
                + deporte.getMaxParticipantes() + " (incluye al organizador)");

        List<Usuario> usuarios = catalogoService.listarUsuariosActivos();
        StringBuilder idsDisponibles = new StringBuilder();
        for (Usuario u : usuarios) {
            if (idsDisponibles.length() > 0) {
                idsDisponibles.append(", ");
            }
            idsDisponibles.append(u.getId()).append(' ').append(primerNombre(u.getNombreCompleto()));
        }
        System.out.println("  Usuarios disponibles: " + idsDisponibles);

        long organizadorId = leerLong("  ID del organizador: ");
        List<Long> invitados = leerIds("  IDs de los demás participantes separados por coma (ENTER = ninguno): ");
        LocalDate fecha = leerFecha("  Fecha (yyyy-MM-dd, ENTER = mañana): ", LocalDate.now().plusDays(1));
        LocalTime inicio = leerHora("  Hora de inicio (HH:mm): ");
        LocalTime fin = leerHora("  Hora de fin (HH:mm): ");
        String observaciones = leerTexto("  Observaciones (opcional): ");

        SolicitudReserva solicitud = new SolicitudReserva(canchaId, organizadorId, fecha, inicio, fin,
                invitados, observaciones.isBlank() ? null : observaciones);
        ResultadoReserva resultado = reservaService.crearReserva(solicitud);

        Reserva reserva = resultado.reserva();
        System.out.println(LINEA);
        System.out.println("  Reserva creada correctamente.");
        System.out.println("  ID reserva       : " + reserva.getId());
        System.out.println("  Cancha           : " + resultado.cancha().getNombre()
                + " (" + resultado.deporte().getNombre() + ")");
        System.out.println("  Fecha y horario  : " + reserva.getFecha() + " de "
                + reserva.getHoraInicio() + " a " + reserva.getHoraFin());
        System.out.println("  Duración         : " + escala2(reserva.getHorasDuracion()) + " horas");
        System.out.println("  Participantes    : " + reserva.getCantidadParticipantes()
                + " (incluye organizador)");
        System.out.println("  Monto total      : " + moneda(reserva.getMontoTotal())
                + "  = " + moneda(resultado.deporte().getTarifaHora())
                + " x " + escala2(reserva.getHorasDuracion()) + " h");
        System.out.println("  Estado           : " + reserva.getEstado());

        Map<Long, String> nombres = new LinkedHashMap<>();
        usuarios.forEach(u -> nombres.put(u.getId(), u.getNombreCompleto()));
        System.out.println("\n  Cuotas generadas:");
        System.out.printf("  %-8s %-28s %-12s %-10s%n", "CUOTA", "PARTICIPANTE", "MONTO", "ESTADO");
        for (var cuota : resultado.cuotas()) {
            System.out.printf("  %-8d %-28s %-12s %-10s%n",
                    cuota.getId(),
                    nombres.getOrDefault(cuota.getParticipanteId(), "Usuario #" + cuota.getParticipanteId()),
                    moneda(cuota.getMontoCuota()),
                    cuota.getEstado());
        }
        System.out.println("\n  Use estos IDs de cuota en el paso 7 para registrar los pagos.");
    }

    // ========================================================================
    // PASO 6: CONSULTAR CUOTAS DE UNA RESERVA
    // ========================================================================
    private void paso6Cuotas() {
        titulo("PASO 6 de 8 - Cuotas generadas de una reserva");
        long reservaId = leerLong("  ID de la reserva: ");
        ResumenPagosReserva resumen = cuotaPagoService.consultarEstadoPagos(reservaId);
        imprimirCabeceraResumen(resumen);

        if (resumen.cuotasPagadas() > 0) {
            System.out.println("\n  CUOTAS PAGADAS:");
            for (DetalleCuotaParticipante d : resumen.pagados()) {
                imprimirDetalleCuota(d, true);
            }
        }
        if (resumen.cuotasPendientes() > 0) {
            System.out.println("\n  CUOTAS PENDIENTES:");
            for (DetalleCuotaParticipante d : resumen.faltanPorPagar()) {
                imprimirDetalleCuota(d, false);
            }
        }
    }

    // ========================================================================
    // PASO 7: REGISTRAR PAGO SIMULADO
    // ========================================================================
    private void paso7RegistrarPago() {
        titulo("PASO 7 de 8 - Registrar pago simulado de una cuota");
        long reservaId = leerLong("  ID de la reserva: ");
        ResumenPagosReserva antes = cuotaPagoService.consultarEstadoPagos(reservaId);

        if (antes.cuotasPendientes() == 0) {
            System.out.println("  Todas las cuotas de la reserva ya están pagadas.");
            System.out.println("  Estado actual de la reserva: " + antes.estadoReserva());
            return;
        }

        System.out.println("  Reserva " + antes.reservaId() + " | " + antes.nombreCancha()
                + " | " + antes.fecha() + " " + antes.horaInicio() + "-" + antes.horaFin());
        System.out.println("\n  Cuotas pendientes:");
        System.out.printf("  %-8s %-28s %-12s%n", "CUOTA", "PARTICIPANTE", "MONTO");
        for (DetalleCuotaParticipante d : antes.faltanPorPagar()) {
            System.out.printf("  %-8d %-28s %-12s%n",
                    d.cuotaId(), d.nombreParticipante(), moneda(d.montoCuota()));
        }

        long cuotaId = leerLong("\n  ID de la cuota a pagar: ");
        boolean pertenece = antes.faltanPorPagar().stream()
                .anyMatch(d -> d.cuotaId() != null && d.cuotaId() == cuotaId);
        if (!pertenece) {
            System.out.println("  La cuota indicada no pertenece a las pendientes de esta reserva.");
            return;
        }

        MedioPago medio = seleccionarMedioPago();
        String numeroOperacion = "";
        if (medio != MedioPago.EFECTIVO) {
            numeroOperacion = leerTexto("  Número de operación: ");
        }

        cuotaPagoService.registrarPago(cuotaId, medio, numeroOperacion, null);
        ResumenPagosReserva despues = cuotaPagoService.consultarEstadoPagos(reservaId);

        System.out.println(LINEA);
        System.out.println("  Pago registrado: cuota " + cuotaId + " mediante " + medio
                + (medio == MedioPago.EFECTIVO ? " (sin número de operación)" : " op=" + numeroOperacion));
        System.out.println("  Recaudado : " + moneda(despues.recaudado())
                + "  |  Falta: " + moneda(despues.pendiente()));
        System.out.println("  Cuotas    : " + despues.cuotasPagadas() + " pagadas de "
                + despues.totalParticipantes());
        if (antes.estadoReserva() != despues.estadoReserva()) {
            System.out.println("\n  *** La reserva cambió de estado: "
                    + antes.estadoReserva() + " -> " + despues.estadoReserva() + " ***");
        } else {
            System.out.println("  Estado de la reserva: " + despues.estadoReserva());
        }
    }

    // ========================================================================
    // PASO 8: ESTADO CONSOLIDADO DE PAGOS
    // ========================================================================
    private void paso8EstadoPagos() {
        titulo("PASO 8 de 8 - Estado de pagos de la reserva");
        long reservaId = leerLong("  ID de la reserva: ");
        ResumenPagosReserva resumen = cuotaPagoService.consultarEstadoPagos(reservaId);
        imprimirCabeceraResumen(resumen);

        System.out.println("\n  Resumen de recaudación:");
        System.out.println("    Monto total      : " + moneda(resumen.montoTotal()));
        System.out.println("    Recaudado        : " + moneda(resumen.recaudado()));
        System.out.println("    Falta por pagar  : " + moneda(resumen.pendiente()));
        System.out.println("    Cuotas pagadas   : " + resumen.cuotasPagadas() + " de "
                + resumen.totalParticipantes());
        System.out.println("    Estado reserva   : " + resumen.estadoReserva());

        if (resumen.cuotasPendientes() == 0) {
            System.out.println("\n  Todas las cuotas están pagadas: reserva CONFIRMADA automáticamente.");
        } else {
            System.out.println("\n  Faltan " + resumen.cuotasPendientes()
                    + " cuota(s) por pagar. Registre los pagos en el paso 7.");
        }

        System.out.println("\n  Pagaron (" + resumen.pagados().size() + "):");
        if (resumen.pagados().isEmpty()) {
            System.out.println("    (ninguno)");
        } else {
            for (DetalleCuotaParticipante d : resumen.pagados()) {
                imprimirDetalleCuota(d, true);
            }
        }

        System.out.println("\n  Faltan por pagar (" + resumen.faltanPorPagar().size() + "):");
        if (resumen.faltanPorPagar().isEmpty()) {
            System.out.println("    (ninguno)");
        } else {
            for (DetalleCuotaParticipante d : resumen.faltanPorPagar()) {
                imprimirDetalleCuota(d, false);
            }
        }
    }

    // ========================================================================
    // PRESENTACIÓN
    // ========================================================================
    private static void imprimirEncabezado(DatabaseConfig config) {
        System.out.println();
        System.out.println("  ==========================================================================");
        System.out.println("    PAGO DE CUOTAS PARA RESERVAS DE CANCHAS - Consola Java 21 + PostgreSQL");
        System.out.println("  ==========================================================================");
        System.out.println("  Base de datos: " + config.getUrl() + " | usuario: " + config.getUser());
        System.out.println();
    }

    private void imprimirMenu() {
        System.out.println();
        System.out.println("  ======================== MENÚ PRINCIPAL ========================");
        System.out.println("   1. Usuarios registrados / registrar organizador");
        System.out.println("   2. Catálogo de deportes (tarifa y límites desde BD)");
        System.out.println("   3. Canchas disponibles");
        System.out.println("   4. Verificar disponibilidad de horario");
        System.out.println("   5. Crear reserva y generar cuotas");
        System.out.println("   6. Consultar cuotas de una reserva");
        System.out.println("   7. Registrar pago de una cuota");
        System.out.println("   8. Consultar estado de pagos de una reserva");
        System.out.println("   0. Salir");
        System.out.println("  ================================================================");
    }

    private static void titulo(String texto) {
        System.out.println();
        System.out.println("  ==========================================================================");
        System.out.println("   " + texto);
        System.out.println("  ==========================================================================");
    }

    private void imprimirCabeceraResumen(ResumenPagosReserva r) {
        System.out.println("  Reserva    : " + r.reservaId() + "  (" + r.estadoReserva() + ")");
        System.out.println("  Cancha     : " + r.nombreCancha() + " (" + r.nombreDeporte() + ")");
        System.out.println("  Fecha      : " + r.fecha() + " de " + r.horaInicio() + " a " + r.horaFin());
        System.out.println("  Monto total: " + moneda(r.montoTotal()));
    }

    private void imprimirDetalleCuota(DetalleCuotaParticipante d, boolean conPago) {
        StringBuilder linea = new StringBuilder();
        linea.append("    Cuota ").append(d.cuotaId())
                .append(" | ").append(d.nombreParticipante())
                .append(" | ").append(moneda(d.montoCuota()))
                .append(" | ").append(d.estado());
        if (conPago && d.fechaPago() != null) {
            linea.append(" | ").append(d.fechaPago().format(FECHA_HORA))
                    .append(" | ").append(d.medioPago());
            if (d.numeroOperacion() != null) {
                linea.append(" | op=").append(d.numeroOperacion());
            }
        }
        System.out.println(linea);
    }

    private Map<Long, String> nombresDeDeportes() {
        Map<Long, String> nombres = new LinkedHashMap<>();
        for (Deporte d : catalogoService.listarDeportesActivos()) {
            nombres.put(d.getId(), d.getNombre());
        }
        return nombres;
    }

    private MedioPago seleccionarMedioPago() {
        MedioPago[] valores = MedioPago.values();
        System.out.println("  Medios de pago:");
        for (int i = 0; i < valores.length; i++) {
            System.out.println("    " + (i + 1) + ". " + valores[i]);
        }
        int opcion = leerEnteroRango("  Seleccione el medio de pago: ", 1, valores.length);
        return valores[opcion - 1];
    }

    private String moneda(BigDecimal monto) {
        BigDecimal valor = (monto == null) ? BigDecimal.ZERO : monto;
        return "S/ " + formatoMoneda.format(valor.setScale(2, RoundingMode.HALF_UP));
    }

    private static String escala2(BigDecimal valor) {
        return (valor == null ? BigDecimal.ZERO : valor).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String primerNombre(String nombreCompleto) {
        if (nombreCompleto == null || nombreCompleto.isBlank()) {
            return "?";
        }
        return nombreCompleto.split("\\s+")[0];
    }

    // ========================================================================
    // LECTURA DE ENTRADA
    // ========================================================================
    private String leerTexto(String prompt) {
        System.out.print(prompt);
        if (!scanner.hasNextLine()) {
            throw new FinDeEntrada();
        }
        return scanner.nextLine().trim();
    }

    private long leerLong(String prompt) {
        while (true) {
            String valor = leerTexto(prompt);
            try {
                return Long.parseLong(valor);
            } catch (NumberFormatException e) {
                System.out.println("  Ingrese un número entero válido.");
            }
        }
    }

    private int leerEnteroRango(String prompt, int min, int max) {
        while (true) {
            String valor = leerTexto(prompt);
            try {
                int numero = Integer.parseInt(valor);
                if (numero >= min && numero <= max) {
                    return numero;
                }
                System.out.println("  Valor fuera de rango (" + min + " a " + max + ").");
            } catch (NumberFormatException e) {
                System.out.println("  Ingrese un número entero válido.");
            }
        }
    }

    private LocalDate leerFecha(String prompt, LocalDate porDefecto) {
        while (true) {
            String valor = leerTexto(prompt);
            if (valor.isBlank() && porDefecto != null) {
                return porDefecto;
            }
            try {
                return LocalDate.parse(valor);
            } catch (DateTimeParseException e) {
                System.out.println("  Formato inválido. Use yyyy-MM-dd (ejemplo: 2026-12-10).");
            }
        }
    }

    private LocalTime leerHora(String prompt) {
        while (true) {
            String valor = leerTexto(prompt);
            try {
                return LocalTime.parse(valor);
            } catch (DateTimeParseException e) {
                System.out.println("  Formato inválido. Use HH:mm (ejemplo: 18:00).");
            }
        }
    }

    private List<Long> leerIds(String prompt) {
        while (true) {
            String valor = leerTexto(prompt);
            if (valor.isBlank()) {
                return new ArrayList<>();
            }
            String[] partes = valor.split("[,;\\s]+");
            List<Long> ids = new ArrayList<>(partes.length);
            boolean valido = true;
            for (String parte : partes) {
                if (parte.isBlank()) {
                    continue;
                }
                try {
                    ids.add(Long.parseLong(parte));
                } catch (NumberFormatException e) {
                    valido = false;
                    break;
                }
            }
            if (valido) {
                return ids;
            }
            System.out.println("  Use solo números separados por coma (ejemplo: 2,3,4).");
        }
    }

    private static final class FinDeEntrada extends RuntimeException {
    }
}
