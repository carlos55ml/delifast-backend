package dev.carlosmoran.delifast.repository;

import dev.carlosmoran.delifast.domain.Pedido;
import dev.carlosmoran.delifast.dto.historico.ResumenHistorico;
import org.springframework.data.jpa.domain.Specification;

/** Fragmento de {@link PedidoRepository}: totales de los pedidos que cumplen un filtro. */
public interface ResumenPedidos {

    ResumenHistorico resumir(Specification<Pedido> filtro);
}
