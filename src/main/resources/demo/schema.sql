-- Esquema de la demostración (H2 en memoria). El de producción es database/schema.sql.
CREATE TABLE usuario (
    id_usuario      BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre          VARCHAR(100) NOT NULL,
    email           VARCHAR(150) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    fecha_creacion  DATETIME DEFAULT CURRENT_TIMESTAMP,
    activo          BOOLEAN NOT NULL DEFAULT TRUE
);

-- ---------------------------------------------------------------------
-- NEGOCIO
-- ---------------------------------------------------------------------
CREATE TABLE negocio (
    id_negocio              BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_usuario_propietario  BIGINT NOT NULL,
    nombre                  VARCHAR(100) NOT NULL,
    tipo_negocio            VARCHAR(20) NOT NULL,
    ubicacion               VARCHAR(150),
    tamano                  VARCHAR(20),
    horario_apertura        TIME,
    horario_cierre          TIME,
    fecha_creacion          DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_negocio_propietario
        FOREIGN KEY (id_usuario_propietario) REFERENCES usuario(id_usuario)
);

-- ---------------------------------------------------------------------
-- USUARIO_NEGOCIO: relación N:M con rol.
-- Un usuario puede tener muchos negocios (varias filas con distinto id_negocio).
-- El único DUEÑO por negocio se garantiza en database/schema.sql.
-- ---------------------------------------------------------------------
CREATE TABLE usuario_negocio (
    id_usuario   BIGINT NOT NULL,
    id_negocio   BIGINT NOT NULL,
    rol          VARCHAR(20) NOT NULL,
    PRIMARY KEY (id_usuario, id_negocio),
    CONSTRAINT fk_un_usuario FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario),
    CONSTRAINT fk_un_negocio FOREIGN KEY (id_negocio) REFERENCES negocio(id_negocio)
);

-- ---------------------------------------------------------------------
-- TIPO_NEGOCIO_CONFIG: config-driven UI. Define, por tipo de negocio,
-- qué campos extra de producto y qué módulos se activan en Angular.
-- ---------------------------------------------------------------------
CREATE TABLE tipo_negocio_config (
    tipo_negocio            VARCHAR(20) PRIMARY KEY,
    campos_producto_extra   VARCHAR(2000),
    modulos_activos         VARCHAR(2000)
);

-- ---------------------------------------------------------------------
-- PRODUCTO: catálogo genérico, con atributos_extra en texto JSON para lo
-- específico de cada rubro (fecha de vencimiento, material, etc.)
-- ---------------------------------------------------------------------
CREATE TABLE producto (
    id_producto     BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_negocio      BIGINT NOT NULL,
    nombre          VARCHAR(150) NOT NULL,
    descripcion     VARCHAR(500),
    precio_venta    DECIMAL(10,2) NOT NULL,
    precio_compra   DECIMAL(10,2),
    stock_actual    INT NOT NULL DEFAULT 0,
    stock_minimo    INT DEFAULT 0,
    categoria       VARCHAR(100),
    atributos_extra VARCHAR(2000),
    fecha_creacion  DATETIME DEFAULT CURRENT_TIMESTAMP,
    activo          BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_producto_negocio FOREIGN KEY (id_negocio) REFERENCES negocio(id_negocio)
);

-- ---------------------------------------------------------------------
-- MOVIMIENTO_INVENTARIO: auditoría de cada entrada/salida/ajuste
-- ---------------------------------------------------------------------
CREATE TABLE movimiento_inventario (
    id_movimiento     BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_negocio        BIGINT NOT NULL,
    id_producto       BIGINT NOT NULL,
    tipo_movimiento   VARCHAR(20) NOT NULL,
    cantidad          INT NOT NULL,
    stock_resultante  INT NOT NULL,
    motivo            VARCHAR(255),
    fecha_movimiento  DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_movimiento_negocio FOREIGN KEY (id_negocio) REFERENCES negocio(id_negocio),
    CONSTRAINT fk_movimiento_producto FOREIGN KEY (id_producto) REFERENCES producto(id_producto)
);

-- ---------------------------------------------------------------------
-- VENTA / DETALLE_VENTA
-- ---------------------------------------------------------------------
CREATE TABLE venta (
    id_venta            BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_negocio          BIGINT NOT NULL,
    id_usuario_vendedor BIGINT,
    total               DECIMAL(10,2) NOT NULL,
    fecha_venta         DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_venta_negocio FOREIGN KEY (id_negocio) REFERENCES negocio(id_negocio),
    CONSTRAINT fk_venta_vendedor FOREIGN KEY (id_usuario_vendedor) REFERENCES usuario(id_usuario)
);

CREATE TABLE detalle_venta (
    id_detalle       BIGINT AUTO_INCREMENT PRIMARY KEY,
    id_venta         BIGINT NOT NULL,
    id_producto      BIGINT NOT NULL,
    cantidad         INT NOT NULL,
    precio_unitario  DECIMAL(10,2) NOT NULL,
    subtotal         DECIMAL(10,2) NOT NULL,
    CONSTRAINT fk_detalle_venta FOREIGN KEY (id_venta) REFERENCES venta(id_venta),
    CONSTRAINT fk_detalle_producto FOREIGN KEY (id_producto) REFERENCES producto(id_producto)
);

-- =====================================================================
-- SEED: configuración inicial por tipo de negocio (para /api/negocios/config/{tipo})
-- =====================================================================


CREATE INDEX idx_detalle_producto ON detalle_venta (id_producto, id_venta);

INSERT INTO tipo_negocio_config (tipo_negocio, campos_producto_extra, modulos_activos) VALUES
('BODEGA', '[]', '{"proveedores":true,"vencimientos":false,"lotes":false}'),
('FERRETERIA', '[{"nombre":"material","tipo":"text","label":"Material"},{"nombre":"unidadMedida","tipo":"text","label":"Unidad de medida"}]', '{"proveedores":true,"vencimientos":false,"lotes":false}'),
('FARMACIA', '[{"nombre":"fechaVencimiento","tipo":"date","label":"Fecha de vencimiento"},{"nombre":"lote","tipo":"text","label":"Lote"},{"nombre":"requiereReceta","tipo":"boolean","label":"Requiere receta"}]', '{"proveedores":true,"vencimientos":true,"lotes":true}');
