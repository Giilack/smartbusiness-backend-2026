package com.smartbusiness.ventas;

import com.smartbusiness.ventas.domain.model.aggregates.Venta;
import com.smartbusiness.ventas.domain.model.entities.DetalleVenta;
import com.smartbusiness.ventas.infrastructure.persistence.jpa.repositories.VentaRepository;
import com.smartbusiness.ventas.interfaces.rest.transform.VentaResponseFromEntityAssembler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.open-in-view=false"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class VentaHistorialTest {
    @Autowired VentaRepository ventas;
    @Autowired PlatformTransactionManager transactions;

    @Test
    void historialConservaDetallesFueraDeTransaccionYAislaElNegocio() {
        var tx = new TransactionTemplate(transactions);
        tx.executeWithoutResult(status -> {
            var venta = Venta.builder().idNegocio(101L).total(new BigDecimal("13.50")).build();
            venta.getDetalles().add(DetalleVenta.builder().venta(venta).idProducto(10L)
                    .cantidad(3).precioUnitario(new BigDecimal("4.50"))
                    .subtotal(new BigDecimal("13.50")).build());
            ventas.saveAndFlush(venta);
            ventas.saveAndFlush(Venta.builder().idNegocio(202L).total(BigDecimal.ONE).build());
        });

        var historial = tx.execute(status -> ventas.findByIdNegocioOrderByFechaVentaDesc(101L));
        assertThat(historial).hasSize(1);
        // Igual que el controlador: transforma después de cerrar la transacción.
        var respuesta = VentaResponseFromEntityAssembler.toResponse(historial.get(0));
        assertThat(respuesta.getTotal()).isEqualByComparingTo("13.50");
        assertThat(respuesta.getDetalles()).hasSize(1);
        assertThat(respuesta.getDetalles().get(0).getCantidad()).isEqualTo(3);
    }
}
