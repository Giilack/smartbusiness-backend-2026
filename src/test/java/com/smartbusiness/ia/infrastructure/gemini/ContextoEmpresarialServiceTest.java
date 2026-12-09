package com.smartbusiness.ia.infrastructure.gemini;

import com.smartbusiness.ia.application.internal.queryservices.ContextoEmpresarialService;
import com.smartbusiness.catalogo.domain.model.aggregates.Producto;
import com.smartbusiness.catalogo.infrastructure.persistence.jpa.repositories.ProductoRepository;
import com.smartbusiness.negocio.infrastructure.persistence.jpa.repositories.NegocioRepository;
import com.smartbusiness.ventas.infrastructure.persistence.jpa.repositories.DetalleVentaRepository;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ContextoEmpresarialServiceTest {
    @Test
    void incluyeCatalogoSinVentasYCostoDesconocidoSinInventarGanancias() {
        var negocios = mock(NegocioRepository.class);
        var productos = mock(ProductoRepository.class);
        var detalles = mock(DetalleVentaRepository.class);
        when(negocios.findById(42L)).thenReturn(Optional.empty());
        when(productos.findByIdNegocioAndActivoTrue(42L)).thenReturn(List.of(
                Producto.builder().idProducto(1L).nombre("Arroz").precioVenta(new BigDecimal("5.00"))
                        .stockActual(8).stockMinimo(2).build()));
        when(detalles.resumenPorProducto(eq(42L), any(), any())).thenReturn(List.of());
        String contexto = new ContextoEmpresarialService(negocios, productos, detalles).construir(42L);
        assertThat(contexto).contains("Arroz", "unidades vendidas 30 días=0", "Sin categoría",
                "no demuestra falta de demanda").doesNotContain("margen bruto unitario estimado a precios actuales=S/");
        verify(productos).findByIdNegocioAndActivoTrue(42L);
        verify(detalles).resumenPorProducto(eq(42L), any(), any());
        verifyNoMoreInteractions(productos, detalles);
    }
}
