-- ============================================================================
-- Esquema y datos semilla para: Pago de cuotas para reservas de canchas
-- Motor: PostgreSQL 14+
-- ============================================================================

BEGIN;

DROP TABLE IF EXISTS cuota_pago CASCADE;
DROP TABLE IF EXISTS reserva CASCADE;
DROP TABLE IF EXISTS cancha CASCADE;
DROP TABLE IF EXISTS usuario CASCADE;
DROP TABLE IF EXISTS deporte CASCADE;

-- ============================================================================
-- 1. DEPORTES Y REGLAS DE NEGOCIO EN BD (sin hardcodeo en Java)
-- ============================================================================
CREATE TABLE deporte (
    id                  BIGSERIAL PRIMARY KEY,
    nombre              VARCHAR(50)    NOT NULL,
    tarifa_hora         NUMERIC(10, 2) NOT NULL,
    min_participantes   INTEGER        NOT NULL,
    max_participantes   INTEGER        NOT NULL,
    activo              BOOLEAN        NOT NULL DEFAULT TRUE,
    creado_en           TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_deporte_nombre UNIQUE (nombre),
    CONSTRAINT chk_deporte_tarifa_positiva CHECK (tarifa_hora > 0),
    CONSTRAINT chk_deporte_min_valido CHECK (min_participantes >= 1),
    CONSTRAINT chk_deporte_rango_participantes CHECK (max_participantes >= min_participantes)
);

-- ============================================================================
-- 2. CANCHAS ASOCIADAS A CADA DEPORTE
-- ============================================================================
CREATE TABLE cancha (
    id          BIGSERIAL PRIMARY KEY,
    deporte_id  BIGINT      NOT NULL,
    nombre      VARCHAR(80) NOT NULL,
    ubicacion   VARCHAR(120),
    estado      VARCHAR(20) NOT NULL DEFAULT 'DISPONIBLE',
    creado_en   TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_cancha_nombre UNIQUE (nombre),
    CONSTRAINT fk_cancha_deporte FOREIGN KEY (deporte_id)
        REFERENCES deporte (id) ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_cancha_estado CHECK (estado IN ('DISPONIBLE', 'MANTENIMIENTO', 'INACTIVA'))
);

CREATE INDEX idx_cancha_deporte ON cancha (deporte_id);

-- ============================================================================
-- 3. USUARIOS (ORGANIZADORES Y PARTICIPANTES)
-- ============================================================================
CREATE TABLE usuario (
    id               BIGSERIAL PRIMARY KEY,
    nombre_completo  VARCHAR(120) NOT NULL,
    email            VARCHAR(120) NOT NULL,
    telefono         VARCHAR(20),
    documento        VARCHAR(20)  NOT NULL,
    activo           BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_en        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_usuario_email UNIQUE (email),
    CONSTRAINT uq_usuario_documento UNIQUE (documento)
);

-- ============================================================================
-- 4. RESERVAS DE CANCHAS
-- ============================================================================
CREATE TABLE reserva (
    id                      BIGSERIAL PRIMARY KEY,
    cancha_id               BIGINT         NOT NULL,
    organizador_id          BIGINT         NOT NULL,
    fecha                   DATE           NOT NULL,
    hora_inicio             TIME           NOT NULL,
    hora_fin                TIME           NOT NULL,
    horas_duracion          NUMERIC(5, 2)  NOT NULL,
    cantidad_participantes  INTEGER        NOT NULL,
    monto_total             NUMERIC(10, 2) NOT NULL,
    estado                  VARCHAR(20)    NOT NULL DEFAULT 'PENDIENTE',
    observaciones           VARCHAR(250),
    creado_en               TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_reserva_cancha FOREIGN KEY (cancha_id)
        REFERENCES cancha (id) ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_reserva_organizador FOREIGN KEY (organizador_id)
        REFERENCES usuario (id) ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_reserva_horario_valido CHECK (hora_fin > hora_inicio),
    CONSTRAINT chk_reserva_horas_positivas CHECK (horas_duracion > 0),
    CONSTRAINT chk_reserva_participantes_positivos CHECK (cantidad_participantes >= 1),
    CONSTRAINT chk_reserva_monto_valido CHECK (monto_total >= 0),
    CONSTRAINT chk_reserva_estado CHECK (estado IN ('PENDIENTE', 'CONFIRMADA', 'CANCELADA'))
);

-- Índice parcial clave para detectar cruces de horario en la misma cancha y fecha
-- (excluye reservas CANCELADA porque esas liberan el turno).
CREATE INDEX idx_reserva_cruce_horario
    ON reserva (cancha_id, fecha, hora_inicio, hora_fin)
    WHERE estado <> 'CANCELADA';

CREATE INDEX idx_reserva_organizador ON reserva (organizador_id);

-- ============================================================================
-- 5. CUOTAS / PAGOS POR PARTICIPANTE
-- ============================================================================
CREATE TABLE cuota_pago (
    id                BIGSERIAL PRIMARY KEY,
    reserva_id        BIGINT         NOT NULL,
    participante_id   BIGINT         NOT NULL,
    monto_cuota       NUMERIC(10, 2) NOT NULL,
    estado            VARCHAR(20)    NOT NULL DEFAULT 'PENDIENTE',
    fecha_pago        TIMESTAMP,
    medio_pago        VARCHAR(30),
    numero_operacion  VARCHAR(60),
    creado_en         TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_cuota_reserva_participante UNIQUE (reserva_id, participante_id),
    CONSTRAINT fk_cuota_reserva FOREIGN KEY (reserva_id)
        REFERENCES reserva (id) ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_cuota_participante FOREIGN KEY (participante_id)
        REFERENCES usuario (id) ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_cuota_monto_positivo CHECK (monto_cuota > 0),
    CONSTRAINT chk_cuota_estado CHECK (estado IN ('PENDIENTE', 'PAGADO')),
    CONSTRAINT chk_cuota_medio_pago CHECK (
        medio_pago IS NULL OR medio_pago IN ('EFECTIVO', 'YAPE', 'PLIN', 'TRANSFERENCIA', 'TARJETA')
    ),
    CONSTRAINT chk_cuota_consistencia_pago CHECK (
        (estado = 'PENDIENTE' AND fecha_pago IS NULL AND medio_pago IS NULL AND numero_operacion IS NULL)
        OR
        (estado = 'PAGADO' AND fecha_pago IS NOT NULL AND medio_pago IS NOT NULL)
    )
);

-- Evita duplicar el mismo número de operación dentro de un mismo medio de pago digital
CREATE UNIQUE INDEX uq_cuota_medio_operacion
    ON cuota_pago (medio_pago, numero_operacion)
    WHERE numero_operacion IS NOT NULL;

CREATE INDEX idx_cuota_participante ON cuota_pago (participante_id);
CREATE INDEX idx_cuota_estado ON cuota_pago (estado);

-- ============================================================================
-- DATOS SEMILLA
-- ============================================================================

-- Deportes y reglas oficiales
INSERT INTO deporte (nombre, tarifa_hora, min_participantes, max_participantes) VALUES
    ('Fútbol',  80.00, 10, 14),
    ('Básquet', 50.00,  6, 10),
    ('Frontón', 30.00,  2,  4);

-- Canchas
INSERT INTO cancha (deporte_id, nombre, ubicacion, estado) VALUES
    (1, 'Cancha Fútbol Norte',   'Sector A - Grass Sintético', 'DISPONIBLE'),
    (1, 'Cancha Fútbol Sur',     'Sector B - Grass Sintético', 'DISPONIBLE'),
    (2, 'Cancha Básquet Techada','Coliseo Principal',          'DISPONIBLE'),
    (3, 'Cancha Frontón 1',      'Zona Raquetas',              'DISPONIBLE');

-- Usuarios (organizadores y participantes)
INSERT INTO usuario (nombre_completo, email, telefono, documento) VALUES
    ('Carlos Mendoza',   'carlos.mendoza@correo.com',   '987654321', '71000001'),
    ('Lucía Paredes',    'lucia.paredes@correo.com',    '987654322', '71000002'),
    ('Mateo Quispe',     'mateo.quispe@correo.com',     '987654323', '71000003'),
    ('Sofía Rojas',      'sofia.rojas@correo.com',      '987654324', '71000004'),
    ('Diego Salazar',    'diego.salazar@correo.com',    '987654325', '71000005'),
    ('Valeria Castro',   'valeria.castro@correo.com',   '987654326', '71000006'),
    ('Andrés Navarro',   'andres.navarro@correo.com',   '987654327', '71000007'),
    ('Camila Torres',    'camila.torres@correo.com',    '987654328', '71000008'),
    ('Jorge Chávez',     'jorge.chavez@correo.com',     '987654329', '71000009'),
    ('Elena Vargas',     'elena.vargas@correo.com',     '987654330', '71000010'),
    ('Bruno Flores',     'bruno.flores@correo.com',     '987654331', '71000011'),
    ('Paula Herrera',    'paula.herrera@correo.com',    '987654332', '71000012');

-- Reservas de ejemplo
-- Reserva 1: Fútbol, 2 horas (18:00 - 20:00), 10 participantes -> 160.00 total (16.00 c/u), CONFIRMADA
INSERT INTO reserva (cancha_id, organizador_id, fecha, hora_inicio, hora_fin, horas_duracion, cantidad_participantes, monto_total, estado, observaciones) VALUES
    (1, 1, CURRENT_DATE + 1, '18:00', '20:00', 2.00, 10, 160.00, 'CONFIRMADA', 'Pichanga semanal de fútbol 7'),
-- Reserva 2: Básquet, 2 horas (19:00 - 21:00), 8 participantes -> 100.00 total (12.50 c/u), PENDIENTE
    (3, 2, CURRENT_DATE + 2, '19:00', '21:00', 2.00,  8, 100.00, 'PENDIENTE',  'Amistoso 4 vs 4'),
-- Reserva 3: Frontón, 1 hora (09:00 - 10:00), 2 participantes -> 30.00 total (15.00 c/u), PENDIENTE
    (4, 3, CURRENT_DATE + 2, '09:00', '10:00', 1.00,  2,  30.00, 'PENDIENTE',  'Partido individual de frontón'),
-- Reserva 4: Fútbol, 1 hora (18:00 - 19:00), CANCELADA (no debe generar cruce de horario)
    (1, 4, CURRENT_DATE + 1, '18:00', '19:00', 1.00, 10,  80.00, 'CANCELADA',  'Cancelada por el organizador');

-- Cuotas de la Reserva 1 (Fútbol - 10 cuotas de 16.00, todas pagadas)
INSERT INTO cuota_pago (reserva_id, participante_id, monto_cuota, estado, fecha_pago, medio_pago, numero_operacion) VALUES
    (1,  1, 16.00, 'PAGADO', CURRENT_TIMESTAMP - INTERVAL '2 hours', 'YAPE',          'YP-20260001'),
    (1,  2, 16.00, 'PAGADO', CURRENT_TIMESTAMP - INTERVAL '2 hours', 'YAPE',          'YP-20260002'),
    (1,  3, 16.00, 'PAGADO', CURRENT_TIMESTAMP - INTERVAL '1 hour',  'PLIN',          'PL-20260001'),
    (1,  4, 16.00, 'PAGADO', CURRENT_TIMESTAMP - INTERVAL '1 hour',  'TRANSFERENCIA', 'TR-20260001'),
    (1,  5, 16.00, 'PAGADO', CURRENT_TIMESTAMP - INTERVAL '50 min',  'EFECTIVO',      NULL),
    (1,  6, 16.00, 'PAGADO', CURRENT_TIMESTAMP - INTERVAL '40 min',  'YAPE',          'YP-20260003'),
    (1,  7, 16.00, 'PAGADO', CURRENT_TIMESTAMP - INTERVAL '30 min',  'TARJETA',       'TJ-20260001'),
    (1,  8, 16.00, 'PAGADO', CURRENT_TIMESTAMP - INTERVAL '20 min',  'PLIN',          'PL-20260002'),
    (1,  9, 16.00, 'PAGADO', CURRENT_TIMESTAMP - INTERVAL '15 min',  'YAPE',          'YP-20260004'),
    (1, 10, 16.00, 'PAGADO', CURRENT_TIMESTAMP - INTERVAL '10 min',  'EFECTIVO',      NULL);

-- Cuotas de la Reserva 2 (Básquet - 8 cuotas de 12.50, pagos parciales)
INSERT INTO cuota_pago (reserva_id, participante_id, monto_cuota, estado, fecha_pago, medio_pago, numero_operacion) VALUES
    (2,  2, 12.50, 'PAGADO',    CURRENT_TIMESTAMP - INTERVAL '30 min', 'YAPE', 'YP-20260005'),
    (2,  3, 12.50, 'PAGADO',    CURRENT_TIMESTAMP - INTERVAL '20 min', 'PLIN', 'PL-20260003'),
    (2,  5, 12.50, 'PAGADO',    CURRENT_TIMESTAMP - INTERVAL '10 min', 'YAPE', 'YP-20260006'),
    (2,  6, 12.50, 'PENDIENTE', NULL, NULL, NULL),
    (2,  7, 12.50, 'PENDIENTE', NULL, NULL, NULL),
    (2,  8, 12.50, 'PENDIENTE', NULL, NULL, NULL),
    (2, 11, 12.50, 'PENDIENTE', NULL, NULL, NULL),
    (2, 12, 12.50, 'PENDIENTE', NULL, NULL, NULL);

-- Cuotas de la Reserva 3 (Frontón - 2 cuotas de 15.00)
INSERT INTO cuota_pago (reserva_id, participante_id, monto_cuota, estado, fecha_pago, medio_pago, numero_operacion) VALUES
    (3, 3, 15.00, 'PAGADO',    CURRENT_TIMESTAMP - INTERVAL '5 min', 'TRANSFERENCIA', 'TR-20260002'),
    (3, 4, 15.00, 'PENDIENTE', NULL, NULL, NULL);

COMMIT;

-- ============================================================================
-- CONSULTA DE REFERENCIA PARA DETECTAR CRUCES DE HORARIO EN LA MISMA CANCHA
-- Dos intervalos [inicio_a, fin_a) y [inicio_b, fin_b) se cruzan cuando:
--   inicio_a < fin_b AND fin_a > inicio_b
-- Parámetros ejemplo: cancha_id = 1, fecha = CURRENT_DATE + 1,
--                     nuevo_inicio = '19:00', nuevo_fin = '21:00'
-- ============================================================================
/*
SELECT r.id, r.cancha_id, r.fecha, r.hora_inicio, r.hora_fin, r.estado
FROM reserva r
WHERE r.cancha_id = :cancha_id
  AND r.fecha = :fecha
  AND r.estado <> 'CANCELADA'
  AND r.hora_inicio < :nuevo_fin
  AND r.hora_fin > :nuevo_inicio;
*/
