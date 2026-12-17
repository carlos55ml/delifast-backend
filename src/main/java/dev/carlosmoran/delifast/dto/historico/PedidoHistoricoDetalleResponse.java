package dev.carlosmoran.delifast.dto.historico;

import dev.carlosmoran.delifast.domain.EstadoIncidencia;
import dev.carlosmoran.delifast.domain.Incidencia;
import dev.carlosmoran.delifast.domain.OrigenIncidencia;
import dev.carlosmoran.delifast.domain.Pedido;
import dev.carlosmoran.delifast.domain.TipoIncidencia;
import dev.carlosmoran.delifast.dto.negocio.PedidoNegocioResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Detalle de un pedido del histórico (solo lectura), igual para el negocio y la administración:
 * el pedido como lo ve el negocio (líneas, totales, reparto y cambios de estado con hora y
 * autor), su negocio y sus incidencias.
 */
public record PedidoHistoricoDetalleResponse(NegocioPedido negocio, PedidoNegocioResponse pedido,
                                             List<IncidenciaPedido> incidencias) {

    @Schema(name = "PedidoHistoricoDetalleNegocio")
    public record NegocioPedido(Long id, String nombre, String localidad, String telefono) {
    }

    @Schema(name = "PedidoHistoricoDetalleIncidencia")
    public record IncidenciaPedido(Long id, TipoIncidencia tipo, EstadoIncidencia estado, OrigenIncidencia origen,
                                   String descripcion, String respuesta, String autor,
                                   OffsetDateTime fechaCreacion, OffsetDateTime fechaResolucion) {

        static IncidenciaPedido de(Incidencia i) {
            return new IncidenciaPedido(i.getId(), i.getTipo(), i.getEstado(), i.getOrigen(), i.getDescripcion(),
                    i.getRespuesta(), i.getAutor() == null ? null : i.getAutor().getNombre(),
                    i.getFechaCreacion(), i.getFechaResolucion());
        }
    }

    public static PedidoHistoricoDetalleResponse de(Pedido p, List<Incidencia> incidencias) {
        return new PedidoHistoricoDetalleResponse(
                new NegocioPedido(p.getNegocio().getId(), p.getNegocio().getNombre(),
                        p.getNegocio().getLocalidad().getNombre(), p.getNegocio().getTelefono()),
                PedidoNegocioResponse.de(p),
                incidencias.stream().map(IncidenciaPedido::de).toList());
    }
}
