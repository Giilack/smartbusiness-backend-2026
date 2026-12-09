package com.smartbusiness.ia.application.internal.queryservices;

import com.smartbusiness.catalogo.infrastructure.persistence.jpa.repositories.ProductoRepository;
import com.smartbusiness.negocio.infrastructure.persistence.jpa.repositories.NegocioRepository;
import com.smartbusiness.ventas.infrastructure.persistence.jpa.repositories.DetalleVentaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Datos de negocio seleccionados explícitamente; no entrega acceso SQL al modelo. */
@Service
@Transactional(readOnly = true)
public class ContextoEmpresarialService {
    private final NegocioRepository negocios;
    private final ProductoRepository productos;
    private final DetalleVentaRepository detalles;

    public ContextoEmpresarialService(NegocioRepository negocios, ProductoRepository productos,
                                      DetalleVentaRepository detalles) {
        this.negocios = negocios;
        this.productos = productos;
        this.detalles = detalles;
    }

    public String construir(Long idNegocio) {
        StringBuilder texto = new StringBuilder("Perfil empresarial:\n");
        negocios.findById(idNegocio).ifPresent(n -> texto.append("Rubro: ").append(n.getTipoNegocio())
                .append("; tamaño: ").append(n.getTamano()).append(".\n"));
        var catalogo = productos.findByIdNegocioAndActivoTrue(idNegocio);
        var ventas = detalles.resumenPorProducto(idNegocio, LocalDateTime.now().minusDays(30), LocalDateTime.now());
        var porProducto = ventas.stream().collect(Collectors.toMap(
                DetalleVentaRepository.ResumenProducto::getIdProducto, Function.identity()));
        BigDecimal ingresos = ventas.stream().map(DetalleVentaRepository.ResumenProducto::getIngresos)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        texto.append("Ingresos por productos vendidos en últimos 30 días: S/ ").append(ingresos)
                .append(". Productos activos: ").append(catalogo.size()).append(".\n");
        texto.append("Categorías activas y cantidad de productos: ").append(catalogo.stream().collect(
                Collectors.groupingBy(p -> p.getCategoria() == null ? "Sin categoría" : p.getCategoria(),
                        Collectors.counting()))).append("\n");
        texto.append("Catálogo activo (máximo 100, primero los de mayores ingresos en 30 días):\n");
        catalogo.stream().sorted((a, b) -> {
            BigDecimal ingresoA = porProducto.containsKey(a.getIdProducto()) ? porProducto.get(a.getIdProducto()).getIngresos() : BigDecimal.ZERO;
            BigDecimal ingresoB = porProducto.containsKey(b.getIdProducto()) ? porProducto.get(b.getIdProducto()).getIngresos() : BigDecimal.ZERO;
            return ingresoB.compareTo(ingresoA);
        }).limit(100).forEach(p -> {
            var venta = porProducto.get(p.getIdProducto());
            texto.append(String.format(Locale.ROOT,
                    "- %s; categoría=%s; precio venta actual=S/ %s; compra actual=S/ %s; stock=%s; mínimo=%s; unidades vendidas 30 días=%d; ingresos 30 días=S/ %s",
                    p.getNombre(), p.getCategoria(), p.getPrecioVenta(), p.getPrecioCompra(), p.getStockActual(),
                    p.getStockMinimo(), venta == null ? 0L : venta.getUnidades(), venta == null ? BigDecimal.ZERO : venta.getIngresos()));
            if (p.getPrecioCompra() != null) {
                texto.append("; margen bruto unitario estimado a precios actuales=S/ ")
                        .append(p.getPrecioVenta().subtract(p.getPrecioCompra()));
            }
            texto.append("\n");
        });
        texto.append("Los ingresos agregados incluyen productos inactivos vendidos en el período. El catálogo muestra solo activos.\n")
                .append("Margen unitario actual no equivale a utilidad histórica ni neta. No hay gastos operativos, costos históricos, presupuesto, clientes ni estudio de mercado en este contexto.\n")
                .append("Cero ventas registradas no demuestra falta de demanda; el negocio puede estar empezando o tener registros incompletos.\n");
        return texto.toString();
    }
}
