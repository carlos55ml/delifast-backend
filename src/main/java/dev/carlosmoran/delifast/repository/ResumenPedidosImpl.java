package dev.carlosmoran.delifast.repository;

import dev.carlosmoran.delifast.domain.EstadoPedido;
import dev.carlosmoran.delifast.domain.OrigenPedido;
import dev.carlosmoran.delifast.domain.Pedido;
import dev.carlosmoran.delifast.dto.historico.ResumenHistorico;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.data.jpa.domain.Specification;

/**
 * Una sola consulta con count y sum(case ...) sobre los pedidos del filtro.
 * Spring Data la encuentra por el nombre (interfaz del fragmento + "Impl").
 */
class ResumenPedidosImpl implements ResumenPedidos {

    @PersistenceContext
    private EntityManager em;

    @Override
    public ResumenHistorico resumir(Specification<Pedido> filtro) {
        var cb = em.getCriteriaBuilder();
        var consulta = cb.createTupleQuery();
        var pedido = consulta.from(Pedido.class);
        var estado = pedido.<EstadoPedido>get("estado");
        var entregado = cb.equal(estado, EstadoPedido.ENTREGADO);
        consulta.multiselect(
                cb.count(pedido),
                contarSi(cb, cb.equal(pedido.get("origen"), OrigenPedido.APP)),
                contarSi(cb, cb.equal(pedido.get("origen"), OrigenPedido.NEGOCIO)),
                contarSi(cb, entregado),
                cb.coalesce(cb.sum(cb.<BigDecimal>selectCase().when(entregado, pedido.get("total"))
                        .otherwise(BigDecimal.ZERO)), BigDecimal.ZERO),
                contarSi(cb, estado.in(EstadoPedido.CANCELADO, EstadoPedido.RECHAZADO)));
        var condicion = filtro.toPredicate(pedido, consulta, cb);
        if (condicion != null) {
            consulta.where(condicion);
        }
        Tuple fila = em.createQuery(consulta).getSingleResult();
        long entregados = numero(fila.get(3));
        BigDecimal facturado = fila.get(4, BigDecimal.class).setScale(2, RoundingMode.HALF_UP);
        return new ResumenHistorico(numero(fila.get(0)), numero(fila.get(1)), numero(fila.get(2)), entregados,
                facturado,
                entregados == 0 ? null : facturado.divide(BigDecimal.valueOf(entregados), 2, RoundingMode.HALF_UP),
                numero(fila.get(5)));
    }

    /** sum(case when condicion then 1 else 0 end) */
    private static jakarta.persistence.criteria.Expression<Integer> contarSi(CriteriaBuilder cb, Predicate condicion) {
        return cb.coalesce(cb.sum(cb.<Integer>selectCase().when(condicion, 1).otherwise(0)), 0);
    }

    private static long numero(Object valor) {
        return valor == null ? 0 : ((Number) valor).longValue();
    }
}
