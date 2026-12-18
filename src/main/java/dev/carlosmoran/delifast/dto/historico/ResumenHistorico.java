package dev.carlosmoran.delifast.dto.historico;

import java.math.BigDecimal;

/**
 * Cifras de todos los pedidos que cumplen el filtro (no solo los de la página), para los
 * indicadores de encima de la tabla. Como en las estadísticas (RF-22), lo facturado suma el
 * total de los pedidos ENTREGADO y el ticket medio es facturado / entregados (nulo sin entregas).
 * facturadoEfectivo + facturadoTarjeta = facturado (lo cobrado por cada método de pago).
 */
public record ResumenHistorico(
        long pedidos,
        long pedidosApp,
        long pedidosNegocio,
        long entregados,
        BigDecimal facturado,
        BigDecimal facturadoEfectivo,
        BigDecimal facturadoTarjeta,
        BigDecimal ticketMedio,
        long canceladosRechazados) {
}
