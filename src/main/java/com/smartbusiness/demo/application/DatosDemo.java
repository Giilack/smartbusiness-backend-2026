package com.smartbusiness.demo.application;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Productos, ventas y movimientos ficticios de las dos últimas semanas. */
@Component
@Profile("demo")
public class DatosDemo {

    /** Las unidades vendidas por semana hacen que aparezcan las alertas de stock y de demanda. */
    private record Item(String nombre, String categoria, String venta, String compra,
                        int stock, int minimo, int semanaAnterior, int semanaActual, String extra) {
    }

    private static final List<Item> BODEGA = List.of(
            new Item("Arroz extra 5 kg", "Abarrotes", "24.90", "20.50", 38, 10, 18, 20, medida("bolsa", 5, "kg")),
            new Item("Aceite vegetal 900 ml", "Abarrotes", "9.80", "7.90", 6, 12, 21, 24, medida("botella", 900, "ml")),
            new Item("Azúcar rubia 1 kg", "Abarrotes", "4.20", "3.30", 11, 15, 19, 20, medida("bolsa", 1, "kg")),
            new Item("Leche evaporada 400 g", "Lácteos", "4.50", "3.70", 72, 24, 34, 36, medida("lata", 400, "g")),
            new Item("Gaseosa 1.5 L", "Bebidas", "7.50", "5.60", 48, 12, 18, 31, medida("botella", 1.5, "L")),
            new Item("Agua sin gas 625 ml", "Bebidas", "1.80", "1.00", 90, 24, 30, 33, medida("botella", 625, "ml")),
            new Item("Fideos spaghetti 500 g", "Abarrotes", "3.60", "2.70", 55, 15, 16, 17, medida("paquete", 500, "g")),
            new Item("Atún en trozos 170 g", "Conservas", "6.90", "5.20", 40, 12, 14, 15, medida("lata", 170, "g")),
            new Item("Papel higiénico x 4", "Limpieza", "7.90", "6.10", 33, 10, 17, 9, medida("paquete", 4, "unidades")),
            new Item("Detergente 750 g", "Limpieza", "10.50", "8.40", 24, 8, 9, 10, medida("bolsa", 750, "g")),
            new Item("Galletas de vainilla x 6", "Snacks", "4.80", "3.50", 60, 18, 20, 22, medida("paquete", 6, "unidades")),
            new Item("Jabón de tocador 125 g", "Limpieza", "3.40", "2.40", 45, 12, 11, 12, medida("unidad", 125, "g")));

    private static final List<Item> FERRETERIA = List.of(
            new Item("Cemento 42.5 kg", "Construcción", "31.50", "27.00", 64, 20, 22, 24, medida("bolsa", 42.5, "kg")),
            new Item("Clavos de 2 pulgadas 1 kg", "Fijación", "8.50", "6.00", 5, 8, 12, 14, medida("kg", 1, "kg")),
            new Item("Pintura látex blanca 4 L", "Pinturas", "46.00", "36.50", 18, 6, 6, 9, medida("balde", 4, "L")),
            new Item("Cinta aislante 18 m", "Electricidad", "4.50", "2.80", 40, 10, 9, 10, medida("rollo", 18, "m")),
            new Item("Foco LED 9 W", "Electricidad", "8.90", "5.70", 52, 15, 14, 15, medida("unidad", 1, "unidades")),
            new Item("Martillo de carpintero", "Herramientas", "32.00", "23.00", 12, 4, 3, 3, medida("unidad", 1, "unidades")));

    private final JdbcTemplate jdbc;

    public DatosDemo(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    void crearPara(Long idDueno) {
        long bodega = crearNegocio(idDueno, "Bodega Santa Rosa", "BODEGA", "Av. Los Olivos 123, Lima", "PEQUENO");
        long empleado = crearEmpleado(bodega);
        cargar(bodega, List.of(idDueno, empleado), BODEGA);

        long ferreteria = crearNegocio(idDueno, "Ferretería El Tornillo", "FERRETERIA", "Jr. Las Palmas 456, Lima", "MEDIANO");
        cargar(ferreteria, List.of(idDueno), FERRETERIA);
    }

    void borrarDe(Long idDueno) {
        String negocios = "(SELECT id_negocio FROM negocio WHERE id_usuario_propietario = ?)";
        List<Long> empleados = jdbc.queryForList("SELECT id_usuario FROM usuario_negocio WHERE rol = 'EMPLEADO' "
                + "AND id_negocio IN " + negocios, Long.class, idDueno);
        jdbc.update("DELETE FROM detalle_venta WHERE id_venta IN (SELECT id_venta FROM venta WHERE id_negocio IN "
                + negocios + ")", idDueno);
        for (String tabla : List.of("venta", "movimiento_inventario", "producto", "usuario_negocio")) {
            jdbc.update("DELETE FROM " + tabla + " WHERE id_negocio IN " + negocios, idDueno);
        }
        jdbc.update("DELETE FROM negocio WHERE id_usuario_propietario = ?", idDueno);
        jdbc.update("DELETE FROM usuario WHERE id_usuario = ?", idDueno);
        // Un empleado puede trabajar también en el negocio de otro visitante.
        for (Long empleado : empleados) {
            jdbc.update("DELETE FROM usuario WHERE id_usuario = ? "
                    + "AND NOT EXISTS (SELECT 1 FROM usuario_negocio un WHERE un.id_usuario = ?) "
                    + "AND NOT EXISTS (SELECT 1 FROM negocio n WHERE n.id_usuario_propietario = ?) "
                    + "AND NOT EXISTS (SELECT 1 FROM venta v WHERE v.id_usuario_vendedor = ?)",
                    empleado, empleado, empleado, empleado);
        }
    }

    private long crearNegocio(Long idDueno, String nombre, String tipo, String ubicacion, String tamano) {
        long id = insertar("id_negocio", "INSERT INTO negocio (id_usuario_propietario, nombre, tipo_negocio, ubicacion, tamano, "
                        + "horario_apertura, horario_cierre) VALUES (?, ?, ?, ?, ?, ?, ?)",
                idDueno, nombre, tipo, ubicacion, tamano, LocalTime.of(8, 0), LocalTime.of(21, 0));
        jdbc.update("INSERT INTO usuario_negocio (id_usuario, id_negocio, rol) VALUES (?, ?, 'DUENO')", idDueno, id);
        return id;
    }

    private long crearEmpleado(long idNegocio) {
        long id = insertar("id_usuario", "INSERT INTO usuario (nombre, email, password_hash) VALUES (?, ?, ?)",
                "Luis Ramos", "luis-" + UUID.randomUUID() + "@smartbusiness.example", "sin-acceso-por-contrasena");
        jdbc.update("INSERT INTO usuario_negocio (id_usuario, id_negocio, rol) VALUES (?, ?, 'EMPLEADO')", id, idNegocio);
        return id;
    }

    private void cargar(long idNegocio, List<Long> vendedores, List<Item> items) {
        LocalDateTime ahora = LocalDateTime.now();
        long[] ids = new long[items.size()];
        int[] stock = new int[items.size()];

        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            ids[i] = insertar("id_producto", "INSERT INTO producto (id_negocio, nombre, precio_venta, precio_compra, stock_actual, "
                            + "stock_minimo, categoria, atributos_extra) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    idNegocio, item.nombre(), new BigDecimal(item.venta()), new BigDecimal(item.compra()),
                    item.stock(), item.minimo(), item.categoria(), item.extra());
            stock[i] = item.stock() + item.semanaAnterior() + item.semanaActual();
            movimiento(idNegocio, ids[i], "ENTRADA", stock[i], stock[i], "Stock inicial", ahora.minusDays(14));
        }

        for (int dia = 13; dia >= 0; dia--) {
            List<int[]> lineas = new ArrayList<>();
            for (int i = 0; i < items.size(); i++) {
                int unidades = unidadesDelDia(items.get(i), dia, i);
                while (unidades > 0) {
                    int cantidad = Math.min(unidades, 2);
                    lineas.add(new int[]{i, cantidad});
                    unidades -= cantidad;
                }
            }
            registrarVentas(idNegocio, vendedores, items, ids, stock, lineas, dia, ahora);
        }
    }

    /** Reparte las unidades de la semana entre sus días (los 6 previos en la anterior y los 7 últimos). */
    private static int unidadesDelDia(Item item, int dia, int desfase) {
        if (dia == 7) {
            return 0; // queda a caballo entre las dos semanas que compara el motor de alertas
        }
        boolean actual = dia < 7;
        int total = actual ? item.semanaActual() : item.semanaAnterior();
        int dias = actual ? 7 : 6;
        int posicion = ((actual ? dia : dia - 8) + desfase) % dias;
        return total / dias + (posicion < total % dias ? 1 : 0);
    }

    private void registrarVentas(long idNegocio, List<Long> vendedores, List<Item> items, long[] ids, int[] stock,
                                 List<int[]> lineas, int dia, LocalDateTime ahora) {
        int tickets = Math.max(1, (int) Math.ceil(lineas.size() / 3.0));
        LocalDate fecha = ahora.toLocalDate().minusDays(dia);
        LocalDateTime apertura = fecha.atTime(8, 0);
        LocalDateTime cierre = fecha.atTime(20, 45);
        if (dia == 0) {
            // Hoy solo hay ventas hasta este momento.
            cierre = ahora.isBefore(cierre) ? ahora : cierre;
            apertura = cierre.isAfter(apertura) ? apertura : fecha.atStartOfDay();
        }
        long paso = Duration.between(apertura, cierre).toSeconds() / tickets;

        for (int t = 0; t < tickets; t++) {
            LocalDateTime hora = apertura.plusSeconds(paso * t + paso / 2);
            List<int[]> ticket = new ArrayList<>();
            for (int l = t; l < lineas.size(); l += tickets) {
                ticket.add(lineas.get(l));
            }
            if (ticket.isEmpty()) {
                continue;
            }
            BigDecimal total = ticket.stream()
                    .map(l -> new BigDecimal(items.get(l[0]).venta()).multiply(BigDecimal.valueOf(l[1])))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            long idVenta = insertar("id_venta", "INSERT INTO venta (id_negocio, id_usuario_vendedor, total, fecha_venta) VALUES (?, ?, ?, ?)",
                    idNegocio, vendedores.get(t % vendedores.size()), total, hora);
            for (int[] l : ticket) {
                BigDecimal precio = new BigDecimal(items.get(l[0]).venta());
                jdbc.update("INSERT INTO detalle_venta (id_venta, id_producto, cantidad, precio_unitario, subtotal) "
                                + "VALUES (?, ?, ?, ?, ?)",
                        idVenta, ids[l[0]], l[1], precio, precio.multiply(BigDecimal.valueOf(l[1])));
                stock[l[0]] -= l[1];
                movimiento(idNegocio, ids[l[0]], "SALIDA", l[1], stock[l[0]], "Venta", hora);
            }
        }
    }

    private void movimiento(long idNegocio, long idProducto, String tipo, int cantidad, int resultante,
                            String motivo, LocalDateTime fecha) {
        jdbc.update("INSERT INTO movimiento_inventario (id_negocio, id_producto, tipo_movimiento, cantidad, "
                        + "stock_resultante, motivo, fecha_movimiento) VALUES (?, ?, ?, ?, ?, ?, ?)",
                idNegocio, idProducto, tipo, cantidad, resultante, motivo, fecha);
    }

    /** Ejecuta un INSERT y devuelve el id generado en la columna indicada. */
    private long insertar(String columnaId, String sql, Object... valores) {
        GeneratedKeyHolder clave = new GeneratedKeyHolder();
        jdbc.update(conexion -> {
            PreparedStatement ps = conexion.prepareStatement(sql, new String[]{columnaId});
            for (int i = 0; i < valores.length; i++) {
                ps.setObject(i + 1, valores[i]);
            }
            return ps;
        }, clave);
        return Objects.requireNonNull(clave.getKey()).longValue();
    }

    private static String medida(String unidadVenta, double contenido, String unidadContenido) {
        String numero = contenido == Math.rint(contenido) ? String.valueOf((long) contenido) : String.valueOf(contenido);
        return "{\"unidadVenta\":\"" + unidadVenta + "\",\"contenido\":" + numero
                + ",\"unidadContenido\":\"" + unidadContenido + "\"}";
    }
}
