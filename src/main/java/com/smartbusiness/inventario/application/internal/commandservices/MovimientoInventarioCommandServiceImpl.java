package com.smartbusiness.inventario.application.internal.commandservices;

import com.smartbusiness.catalogo.domain.model.aggregates.Producto;
import com.smartbusiness.catalogo.infrastructure.persistence.jpa.repositories.ProductoRepository;
import com.smartbusiness.inventario.domain.model.aggregates.MovimientoInventario;
import com.smartbusiness.inventario.domain.model.commands.CorregirMotivoMovimientoCommand;
import com.smartbusiness.inventario.domain.model.commands.RegistrarMovimientoCommand;
import com.smartbusiness.negocio.domain.model.valueobjects.RolNegocio;
import com.smartbusiness.inventario.domain.model.valueobjects.TipoMovimiento;
import com.smartbusiness.inventario.domain.services.MovimientoInventarioCommandService;
import com.smartbusiness.inventario.infrastructure.persistence.jpa.repositories.MovimientoInventarioRepository;
import com.smartbusiness.shared.domain.exceptions.AccesoNoAutorizadoException;
import com.smartbusiness.shared.domain.exceptions.ReglaNegocioException;
import com.smartbusiness.shared.domain.exceptions.ResourceNotFoundException;
import com.smartbusiness.shared.infrastructure.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class MovimientoInventarioCommandServiceImpl implements MovimientoInventarioCommandService {

    private final MovimientoInventarioRepository movimientoRepository;
    private final ProductoRepository productoRepository;

    public MovimientoInventarioCommandServiceImpl(MovimientoInventarioRepository movimientoRepository,
                                                  ProductoRepository productoRepository) {
        this.movimientoRepository = movimientoRepository;
        this.productoRepository = productoRepository;
    }

    /**
     * Registra un movimiento de inventario y actualiza el stock del producto
     * en la misma transacción, para que nunca queden desincronizados.
     */
    @Override
    @Transactional
    public MovimientoInventario handle(RegistrarMovimientoCommand command) {
        Long idNegocio = obtenerNegocioActivo();

        Producto producto = productoRepository.findById(command.idProducto())
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado"));

        if (!producto.getIdNegocio().equals(idNegocio)) {
            throw new AccesoNoAutorizadoException("El producto no pertenece al negocio activo");
        }

        if (!Boolean.TRUE.equals(producto.getActivo())) {
            throw new ReglaNegocioException("El producto \"" + producto.getNombre()
                    + "\" está desactivado. Reactívalo desde Productos para registrar movimientos.");
        }

        if (command.tipoMovimiento() == TipoMovimiento.SALIDA
                && command.cantidad() > producto.getStockActual()) {
            throw new ReglaNegocioException("Stock insuficiente para \"" + producto.getNombre()
                    + "\": hay " + producto.getStockActual() + " y se intentó retirar " + command.cantidad() + ".");
        }

        int nuevoStock = calcularNuevoStock(producto.getStockActual(), command.tipoMovimiento(), command.cantidad());
        producto.setStockActual(nuevoStock);
        productoRepository.save(producto);

        MovimientoInventario movimiento = MovimientoInventario.builder()
                .idNegocio(idNegocio)
                .idProducto(producto.getIdProducto())
                .tipoMovimiento(command.tipoMovimiento())
                .cantidad(command.cantidad())
                .stockResultante(nuevoStock)
                .motivo(command.motivo())
                .build();

        return movimientoRepository.save(movimiento);
    }

    private int calcularNuevoStock(int stockActual, TipoMovimiento tipo, int cantidad) {
        return switch (tipo) {
            case ENTRADA -> stockActual + cantidad;
            case SALIDA -> Math.max(0, stockActual - cantidad);
            case AJUSTE -> cantidad; // ajuste fija el stock directamente
        };
    }

    /** Marca que se agrega al motivo corregido, para que quede rastro del cambio. */
    private static final String MARCA_CORREGIDO = " (corregido)";

    @Override
    @Transactional
    public MovimientoInventario handle(CorregirMotivoMovimientoCommand command) {
        Long idNegocio = obtenerNegocioActivo();
        MovimientoInventario movimiento = movimientoRepository.findById(command.idMovimiento())
                .orElseThrow(() -> new ResourceNotFoundException("Movimiento no encontrado"));

        if (!movimiento.getIdNegocio().equals(idNegocio)) {
            throw new AccesoNoAutorizadoException("El movimiento no pertenece al negocio activo");
        }
        // Las salidas que genera una venta se corrigen anulando o ajustando, no editando el texto.
        if ("Venta".equals(movimiento.getMotivo())) {
            throw new ReglaNegocioException("Este movimiento lo generó una venta y no se puede editar. "
                    + "Si la cantidad fue incorrecta, registra un ajuste.");
        }
        // El empleado puede corregir sus errores recientes; pasado un día, solo el dueño.
        boolean esDueno = TenantContext.getRolActual() == RolNegocio.DUENO;
        if (!esDueno && movimiento.getFechaMovimiento() != null
                && movimiento.getFechaMovimiento().isBefore(LocalDateTime.now().minusHours(24))) {
            throw new AccesoNoAutorizadoException("Pasadas 24 horas, solo el dueño puede corregir el motivo de un movimiento.");
        }

        String nuevo = command.motivo() == null ? "" : command.motivo().trim();
        if (nuevo.endsWith(MARCA_CORREGIDO)) {
            nuevo = nuevo.substring(0, nuevo.length() - MARCA_CORREGIDO.length()).trim();
        }
        if (nuevo.isEmpty()) {
            throw new ReglaNegocioException("Escribe el motivo correcto.");
        }
        movimiento.setMotivo(nuevo + MARCA_CORREGIDO);
        return movimientoRepository.save(movimiento);
    }

    private Long obtenerNegocioActivo() {
        Long idNegocio = TenantContext.getNegocioActual();
        if (idNegocio == null) {
            throw new AccesoNoAutorizadoException("No se especificó un negocio activo (header X-Id-Negocio)");
        }
        return idNegocio;
    }
}
