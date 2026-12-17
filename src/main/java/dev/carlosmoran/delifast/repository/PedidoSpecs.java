package dev.carlosmoran.delifast.repository;

import dev.carlosmoran.delifast.config.ClockConfig;
import dev.carlosmoran.delifast.domain.EstadoPedido;
import dev.carlosmoran.delifast.domain.Pedido;
import dev.carlosmoran.delifast.dto.historico.FiltroPedidos;
import jakarta.persistence.criteria.JoinType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/**
 * Filtros del histórico de pedidos como Specifications de Spring Data JPA (Criteria API):
 * solo se añade a la consulta la condición de cada filtro que llega.
 */
public final class PedidoSpecs {

    private PedidoSpecs() {
    }

    public static Specification<Pedido> de(FiltroPedidos f) {
        List<Specification<Pedido>> condiciones = new ArrayList<>();
        if (f.negocioId() != null) {
            condiciones.add((p, q, cb) -> cb.equal(p.get("negocio").get("id"), f.negocioId()));
        }
        if (f.localidadId() != null) {
            condiciones.add((p, q, cb) -> cb.equal(p.get("negocio").get("localidad").get("id"), f.localidadId()));
        }
        if (f.desde() != null) {
            var inicio = f.desde().atStartOfDay(ClockConfig.ZONA).toOffsetDateTime();
            condiciones.add((p, q, cb) -> cb.greaterThanOrEqualTo(p.get("fechaCreacion"), inicio));
        }
        if (f.hasta() != null) {
            // "hasta" incluye todo ese día: menor que el inicio del día siguiente.
            var fin = f.hasta().plusDays(1).atStartOfDay(ClockConfig.ZONA).toOffsetDateTime();
            condiciones.add((p, q, cb) -> cb.lessThan(p.get("fechaCreacion"), fin));
        }
        if (!f.estados().isEmpty()) {
            condiciones.add((p, q, cb) -> p.get("estado").in(f.estados()));
        }
        if (f.soloAceptados()) {
            condiciones.add((p, q, cb) -> cb.not(p.get("estado").in(EstadoPedido.CANCELADO, EstadoPedido.RECHAZADO)));
        }
        if (f.origen() != null) {
            condiciones.add((p, q, cb) -> cb.equal(p.get("origen"), f.origen()));
        }
        if (f.metodoPago() != null) {
            condiciones.add((p, q, cb) -> cb.equal(p.get("metodoPago"), f.metodoPago()));
        }
        if (f.repartidorId() != null) {
            condiciones.add((p, q, cb) -> cb.equal(
                    p.join("reparto", JoinType.LEFT).get("repartidor").get("id"), f.repartidorId()));
        }
        if (f.texto() != null) {
            String patron = "%" + escaparLike(f.texto().toLowerCase(Locale.ROOT)) + "%";
            condiciones.add((p, q, cb) -> {
                var cliente = p.join("cliente", JoinType.LEFT);
                return cb.or(
                        cb.like(cb.lower(p.get("codigo")), patron, '\\'),
                        cb.like(cb.lower(cb.coalesce(cliente.get("nombre"), p.get("nombreCliente"))), patron, '\\'),
                        cb.like(p.get("telefonoContacto"), patron, '\\'));
            });
        }
        return Specification.allOf(condiciones);
    }

    /** Los comodines que escribe el usuario (% y _) se buscan como texto normal. */
    static String escaparLike(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
