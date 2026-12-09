package com.smartbusiness.ventas.infrastructure.persistence.jpa.repositories;

import com.smartbusiness.ventas.domain.model.entities.DetalleVenta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface DetalleVentaRepository extends JpaRepository<DetalleVenta, Long> {

    interface ResumenProducto {
        Long getIdProducto();
        Long getUnidades();
        java.math.BigDecimal getIngresos();
    }

    @Query("SELECT d.idProducto AS idProducto, SUM(d.cantidad) AS unidades, SUM(d.subtotal) AS ingresos " +
           "FROM DetalleVenta d WHERE d.venta.idNegocio = :idNegocio " +
           "AND d.venta.fechaVenta >= :desde AND d.venta.fechaVenta < :hasta GROUP BY d.idProducto")
    List<ResumenProducto> resumenPorProducto(@Param("idNegocio") Long idNegocio,
                                             @Param("desde") LocalDateTime desde,
                                             @Param("hasta") LocalDateTime hasta);

    // Usado por el motor de IA (fase A/B) para calcular rotación y demanda por producto
    @Query("SELECT d FROM DetalleVenta d WHERE d.venta.idNegocio = :idNegocio " +
           "AND d.idProducto = :idProducto AND d.venta.fechaVenta >= :desde")
    List<DetalleVenta> findPorProductoDesde(@Param("idNegocio") Long idNegocio,
                                              @Param("idProducto") Long idProducto,
                                              @Param("desde") LocalDateTime desde);
}
