package dev.carlosmoran.delifast.dto.historico;

import dev.carlosmoran.delifast.domain.EstadoPedido;
import dev.carlosmoran.delifast.domain.MetodoPago;
import dev.carlosmoran.delifast.domain.OrigenPedido;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Filtros del histórico (todos opcionales). Las fechas son días de Europe/Madrid y los dos
 * extremos se incluyen. {@code texto} busca en el código del pedido, el nombre del cliente y
 * el teléfono. {@code soloAceptados} quita los pedidos CANCELADO y RECHAZADO.
 * {@code negocioId} y {@code localidadId} solo los usa la administración: en el panel del
 * negocio el negocio sale siempre del token.
 */
public record FiltroPedidos(
        LocalDate desde,
        LocalDate hasta,
        List<EstadoPedido> estados,
        OrigenPedido origen,
        MetodoPago metodoPago,
        UUID repartidorId,
        String texto,
        Long negocioId,
        Long localidadId,
        boolean soloAceptados) {

    public FiltroPedidos {
        estados = estados == null ? List.of() : List.copyOf(estados);
        texto = texto == null || texto.isBlank() ? null : texto.strip();
    }

    /** Sin el filtro "solo aceptados". */
    public FiltroPedidos(LocalDate desde, LocalDate hasta, List<EstadoPedido> estados, OrigenPedido origen,
                         MetodoPago metodoPago, UUID repartidorId, String texto, Long negocioId, Long localidadId) {
        this(desde, hasta, estados, origen, metodoPago, repartidorId, texto, negocioId, localidadId, false);
    }

    /** El mismo filtro limitado a un negocio (el del token en el panel del negocio). */
    public FiltroPedidos delNegocio(Long negocio) {
        return new FiltroPedidos(desde, hasta, estados, origen, metodoPago, repartidorId, texto, negocio, null,
                soloAceptados);
    }
}
