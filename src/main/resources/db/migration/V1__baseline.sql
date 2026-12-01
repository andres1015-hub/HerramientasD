-- Esquema base versionado. Se puede aplicar sobre una base existente creada
-- antes por Hibernate (baseline-on-migrate) porque usa IF NOT EXISTS y ajusta
-- los tipos monetarios cuando todavía eran double precision.

CREATE TABLE IF NOT EXISTS usuarios (
    id_usuarios BIGSERIAL PRIMARY KEY,
    nombre      VARCHAR(30)  NOT NULL,
    apellido    VARCHAR(30)  NOT NULL,
    dni         VARCHAR(11)  NOT NULL,
    password    VARCHAR(100) NOT NULL,
    rol         VARCHAR(30)  NOT NULL,
    estado      VARCHAR(30)  NOT NULL,
    CONSTRAINT ux_usuarios_dni UNIQUE (dni)
);

CREATE TABLE IF NOT EXISTS producto (
    id_producto  BIGSERIAL PRIMARY KEY,
    nombre       VARCHAR(50)    NOT NULL,
    stock        INTEGER        NOT NULL,
    tipo         VARCHAR(30)    NOT NULL,
    precio       NUMERIC(12, 2) NOT NULL,
    activo       BOOLEAN        NOT NULL DEFAULT TRUE,
    stock_minimo INTEGER        NOT NULL DEFAULT 5
);

CREATE TABLE IF NOT EXISTS paquete (
    id_paquete           BIGSERIAL PRIMARY KEY,
    pedido               VARCHAR(50) NOT NULL,
    estado               VARCHAR(30) NOT NULL,
    id_usuario           BIGINT      NOT NULL,
    fecha_creacion       TIMESTAMP(6),
    fecha_cambio_estado  TIMESTAMP(6),
    motivo_cancelacion   VARCHAR(255),
    CONSTRAINT fk_paquete_usuario FOREIGN KEY (id_usuario) REFERENCES usuarios (id_usuarios)
);

CREATE TABLE IF NOT EXISTS detalle_paquete (
    id_detalles     BIGSERIAL PRIMARY KEY,
    codigo_qr       VARCHAR(255)   NOT NULL,
    id_paquete      BIGINT         NOT NULL,
    id_producto     BIGINT         NOT NULL,
    cantidad        INTEGER        NOT NULL,
    nombre_producto VARCHAR(50)    NOT NULL,
    tipo_producto   VARCHAR(30)    NOT NULL,
    precio_unitario NUMERIC(12, 2) NOT NULL,
    fecha_emision   TIMESTAMP(6)   NOT NULL,
    CONSTRAINT ux_detalle_paquete_qr UNIQUE (codigo_qr),
    CONSTRAINT fk_detalle_paquete FOREIGN KEY (id_paquete) REFERENCES paquete (id_paquete),
    CONSTRAINT fk_detalle_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto)
);

CREATE TABLE IF NOT EXISTS movimiento_stock (
    id_movimiento BIGSERIAL PRIMARY KEY,
    id_producto   BIGINT      NOT NULL,
    tipo          VARCHAR(20) NOT NULL,
    cantidad      INTEGER     NOT NULL,
    stock_anterior INTEGER    NOT NULL,
    stock_nuevo   INTEGER     NOT NULL,
    referencia    VARCHAR(100),
    usuario_dni   VARCHAR(20),
    fecha         TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_movimiento_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto)
);

CREATE TABLE IF NOT EXISTS auditoria_evento (
    id_evento   BIGSERIAL PRIMARY KEY,
    fecha       TIMESTAMP(6) NOT NULL,
    usuario_dni VARCHAR(20),
    accion      VARCHAR(40) NOT NULL,
    entidad     VARCHAR(30) NOT NULL,
    entidad_id  BIGINT,
    detalle     VARCHAR(500)
);

CREATE TABLE IF NOT EXISTS idempotencia (
    id             BIGSERIAL PRIMARY KEY,
    clave          VARCHAR(200) NOT NULL,
    endpoint       VARCHAR(150) NOT NULL,
    hash_solicitud VARCHAR(64)  NOT NULL,
    estado         VARCHAR(20)  NOT NULL,
    codigo         INTEGER,
    respuesta      TEXT,
    creado_en      TIMESTAMP(6) NOT NULL,
    actualizado_en TIMESTAMP(6) NOT NULL,
    CONSTRAINT ux_idempotencia_clave UNIQUE (clave)
);

-- Columnas incorporadas después del esquema original (bases creadas con ddl-auto=update).
ALTER TABLE producto ADD COLUMN IF NOT EXISTS activo BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE producto ADD COLUMN IF NOT EXISTS stock_minimo INTEGER NOT NULL DEFAULT 5;
ALTER TABLE paquete ADD COLUMN IF NOT EXISTS fecha_creacion TIMESTAMP(6);
ALTER TABLE paquete ADD COLUMN IF NOT EXISTS fecha_cambio_estado TIMESTAMP(6);
ALTER TABLE paquete ADD COLUMN IF NOT EXISTS motivo_cancelacion VARCHAR(255);

-- Migración de dinero de double precision a NUMERIC(12,2).
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema() AND table_name = 'producto'
          AND column_name = 'precio' AND data_type = 'double precision'
    ) THEN
        ALTER TABLE producto ALTER COLUMN precio TYPE NUMERIC(12, 2)
            USING ROUND(precio::numeric, 2);
    END IF;
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema() AND table_name = 'detalle_paquete'
          AND column_name = 'precio_unitario' AND data_type = 'double precision'
    ) THEN
        ALTER TABLE detalle_paquete ALTER COLUMN precio_unitario TYPE NUMERIC(12, 2)
            USING ROUND(precio_unitario::numeric, 2);
    END IF;
END $$;

-- El número de pedido debe ser único sin distinguir mayúsculas/minúsculas.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM paquete GROUP BY LOWER(pedido) HAVING COUNT(*) > 1
    ) THEN
        RAISE EXCEPTION 'Existen números de pedido duplicados; resuélvelos antes de aplicar la restricción única';
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS ux_paquete_pedido_lower ON paquete (LOWER(pedido));
CREATE UNIQUE INDEX IF NOT EXISTS ux_usuarios_dni ON usuarios (dni);

-- Índices para filtros y ordenamientos frecuentes.
CREATE INDEX IF NOT EXISTS idx_producto_activo ON producto (activo);
CREATE INDEX IF NOT EXISTS idx_producto_tipo ON producto (tipo);
CREATE INDEX IF NOT EXISTS idx_producto_nombre_lower ON producto (LOWER(nombre));

CREATE INDEX IF NOT EXISTS idx_paquete_estado ON paquete (estado);
CREATE INDEX IF NOT EXISTS idx_paquete_fecha_creacion ON paquete (fecha_creacion);

CREATE INDEX IF NOT EXISTS idx_detalle_paquete ON detalle_paquete (id_paquete);
CREATE INDEX IF NOT EXISTS idx_detalle_producto ON detalle_paquete (id_producto);

CREATE INDEX IF NOT EXISTS idx_movimiento_producto ON movimiento_stock (id_producto);
CREATE INDEX IF NOT EXISTS idx_movimiento_fecha ON movimiento_stock (fecha);
CREATE INDEX IF NOT EXISTS idx_movimiento_tipo ON movimiento_stock (tipo);

CREATE INDEX IF NOT EXISTS idx_auditoria_fecha ON auditoria_evento (fecha);
CREATE INDEX IF NOT EXISTS idx_auditoria_accion ON auditoria_evento (accion);
CREATE INDEX IF NOT EXISTS idx_auditoria_entidad ON auditoria_evento (entidad);
CREATE INDEX IF NOT EXISTS idx_auditoria_usuario ON auditoria_evento (usuario_dni);
