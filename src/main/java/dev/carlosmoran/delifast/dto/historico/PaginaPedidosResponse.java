package dev.carlosmoran.delifast.dto.historico;

import java.util.List;
import org.springframework.data.domain.Page;

/** Una página del histórico. {@code pagina} empieza en 0. */
public record PaginaPedidosResponse(
        List<PedidoHistoricoResponse> contenido,
        int pagina,
        int tamano,
        long totalElementos,
        int totalPaginas,
        ResumenHistorico resumen) {

    public static PaginaPedidosResponse de(Page<PedidoHistoricoResponse> pagina, ResumenHistorico resumen) {
        return new PaginaPedidosResponse(pagina.getContent(), pagina.getNumber(), pagina.getSize(),
                pagina.getTotalElements(), pagina.getTotalPages(), resumen);
    }
}
