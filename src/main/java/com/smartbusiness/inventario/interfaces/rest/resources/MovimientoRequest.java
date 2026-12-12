package com.smartbusiness.inventario.interfaces.rest.resources;

import com.smartbusiness.inventario.domain.model.valueobjects.TipoMovimiento;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MovimientoRequest {

    @NotNull(message = "Selecciona un producto")
    private Long idProducto;

    @NotNull(message = "Selecciona el tipo de movimiento")
    private TipoMovimiento tipoMovimiento;

    @NotNull(message = "La cantidad es obligatoria")
    @Positive(message = "La cantidad debe ser mayor que cero")
    private Integer cantidad;

    private String motivo;
}
