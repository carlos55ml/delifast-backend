package dev.carlosmoran.delifast.dto.historico;

import dev.carlosmoran.delifast.domain.EstadoPedido;
import dev.carlosmoran.delifast.domain.LineaPedido;
import dev.carlosmoran.delifast.domain.MetodoPago;
import dev.carlosmoran.delifast.domain.OrigenPedido;
import dev.carlosmoran.delifast.domain.Pedido;
import dev.carlosmoran.delifast.domain.Reparto;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Fila del histórico de pedidos (tabla del negocio y de la administración). El detalle completo
 * se pide aparte: {@code GET /negocio/pedidos/{id}} o {@code GET /admin/pedidos/{id}}.
 */
public record PedidoHistoricoResponse(
        Long id,
        String codigo,
        OffsetDateTime fechaCreacion,
        EstadoPedido estado,
        OrigenPedido origen,
        NegocioRef negocio,
        String cliente,
        String telefonoContacto,
        MetodoPago metodoPago,
        int unidades,
        BigDecimal total,
        String repartidor,
        OffsetDateTime fechaEntrega) {

    @Schema(name = "PedidoHistoricoNegocio")
    public record NegocioRef(Long id, String nombre, String localidad) {
    }

    public static PedidoHistoricoResponse de(Pedido p) {
        Reparto r = p.getReparto();
        return new PedidoHistoricoResponse(p.getId(), p.getCodigo(), p.getFechaCreacion(), p.getEstado(),
                p.getOrigen(),
                new NegocioRef(p.getNegocio().getId(), p.getNegocio().getNombre(),
                        p.getNegocio().getLocalidad().getNombre()),
                p.nombreParaMostrar(), p.getTelefonoContacto(), p.getMetodoPago(),
                p.getLineas().stream().mapToInt(LineaPedido::getCantidad).sum(),
                p.getTotal(),
                r == null ? null : r.getRepartidor().getNombre(),
                r == null ? null : r.getFechaEntrega());
    }
}
