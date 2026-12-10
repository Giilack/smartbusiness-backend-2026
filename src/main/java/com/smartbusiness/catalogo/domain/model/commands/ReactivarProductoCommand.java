package com.smartbusiness.catalogo.domain.model.commands;

/** Command: vuelve a activar un producto desactivado (deshace el borrado lógico). */
public record ReactivarProductoCommand(Long idProducto) {
}
