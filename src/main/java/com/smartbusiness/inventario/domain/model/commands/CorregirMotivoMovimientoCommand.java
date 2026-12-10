package com.smartbusiness.inventario.domain.model.commands;

/**
 * Command: corrige el motivo de un movimiento registrado por error.
 * Solo cambia el texto del motivo; la cantidad se corrige con un nuevo ajuste
 * para no alterar el historial del stock.
 */
public record CorregirMotivoMovimientoCommand(Long idMovimiento, String motivo) {
}
