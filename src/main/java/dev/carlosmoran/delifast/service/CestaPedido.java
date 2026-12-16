package dev.carlosmoran.delifast.service;

import dev.carlosmoran.delifast.domain.Negocio;
import dev.carlosmoran.delifast.domain.Pedido;
import dev.carlosmoran.delifast.domain.Producto;
import dev.carlosmoran.delifast.dto.cliente.NuevoPedidoRequest;
import dev.carlosmoran.delifast.exception.ReglaNegocioException;
import dev.carlosmoran.delifast.repository.ProductoRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Reglas comunes al crear un pedido, lo haga el cliente (RF-08) o el negocio (RF-32): los precios
 * salen de la base de datos, los productos deben ser de la carta y estar disponibles, y el
 * subtotal debe llegar al pedido mínimo.
 */
final class CestaPedido {

    static final int MAXIMO_UNIDADES = 50;

    private CestaPedido() {
    }

    /** Añade las líneas (sumando las repetidas), calcula el total y comprueba el pedido mínimo. */
    static void rellenar(Pedido pedido, Negocio negocio, List<NuevoPedidoRequest.Linea> lineas,
                         ProductoRepository productos) {
        Map<Long, Integer> unidades = unidadesPorProducto(lineas);
        Map<Long, Producto> encontrados = productos.findAllById(unidades.keySet()).stream()
                .collect(Collectors.toMap(Producto::getId, Function.identity()));
        unidades.forEach((productoId, cantidad) -> {
            Producto producto = encontrados.get(productoId);
            if (producto == null || !producto.isActivo()
                    || !producto.getCategoria().getNegocio().getId().equals(negocio.getId())) {
                throw new ReglaNegocioException("El producto " + productoId + " no está en la carta de " + negocio.getNombre());
            }
            if (!producto.isDisponible()) {
                throw new ReglaNegocioException(producto.getNombre() + " está agotado");
            }
            pedido.anadirLinea(producto, cantidad);
        });
        pedido.calcularTotal();
        if (pedido.getSubtotal().compareTo(negocio.getPedidoMinimo()) < 0) {
            throw new ReglaNegocioException("El pedido mínimo de " + negocio.getNombre() + " es de "
                    + negocio.getPedidoMinimo().toPlainString() + " €");
        }
    }

    /** Suma las líneas repetidas del mismo producto, conservando el orden. */
    private static Map<Long, Integer> unidadesPorProducto(List<NuevoPedidoRequest.Linea> lineas) {
        Map<Long, Integer> unidades = new LinkedHashMap<>();
        lineas.forEach(l -> unidades.merge(l.productoId(), l.cantidad(), Integer::sum));
        unidades.forEach((id, n) -> {
            if (n > MAXIMO_UNIDADES) {
                throw new ReglaNegocioException("No se pueden pedir más de " + MAXIMO_UNIDADES + " unidades de un producto");
            }
        });
        return unidades;
    }
}
