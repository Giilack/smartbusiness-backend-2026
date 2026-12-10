package com.smartbusiness.ventas.infrastructure.persistence.jpa.repositories;

import com.smartbusiness.ventas.domain.model.aggregates.Venta;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface VentaRepository extends JpaRepository<Venta, Long> {

    // Trae los detalles en la misma consulta. En la nube open-in-view está
    // desactivado y, sin esto, leerlos después fallaba (LazyInitializationException → error 500).
    @EntityGraph(attributePaths = "detalles")
    List<Venta> findByIdNegocioOrderByFechaVentaDesc(Long idNegocio);

    @EntityGraph(attributePaths = "detalles")
    @Query("SELECT v FROM Venta v WHERE v.idNegocio = :idNegocio AND v.fechaVenta BETWEEN :desde AND :hasta")
    List<Venta> findEntreFechas(@Param("idNegocio") Long idNegocio,
                                 @Param("desde") LocalDateTime desde,
                                 @Param("hasta") LocalDateTime hasta);
}
