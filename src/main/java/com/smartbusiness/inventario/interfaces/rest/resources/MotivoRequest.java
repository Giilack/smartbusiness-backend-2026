package com.smartbusiness.inventario.interfaces.rest.resources;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MotivoRequest(
        @NotBlank(message = "Escribe el motivo correcto")
        @Size(max = 180, message = "El motivo puede tener como máximo 180 caracteres")
        String motivo
) {
}
