package dev.carlosmoran.delifast.service;

import dev.carlosmoran.delifast.domain.Negocio;
import dev.carlosmoran.delifast.domain.Pedido;
import dev.carlosmoran.delifast.dto.historico.FiltroPedidos;
import dev.carlosmoran.delifast.dto.historico.FormatoExportacion;
import dev.carlosmoran.delifast.dto.historico.OrdenHistorico;
import dev.carlosmoran.delifast.dto.historico.PaginaPedidosResponse;
import dev.carlosmoran.delifast.dto.historico.ModoExportacion;
import dev.carlosmoran.delifast.dto.historico.PedidoHistoricoDetalleResponse;
import dev.carlosmoran.delifast.dto.historico.PedidoHistoricoResponse;
import dev.carlosmoran.delifast.exception.RecursoNoEncontradoException;
import dev.carlosmoran.delifast.exception.ReglaNegocioException;
import dev.carlosmoran.delifast.exception.ValidacionException;
import dev.carlosmoran.delifast.repository.IncidenciaRepository;
import dev.carlosmoran.delifast.repository.PedidoRepository;
import dev.carlosmoran.delifast.repository.PedidoSpecs;
import dev.carlosmoran.delifast.security.UsuarioAutenticado;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Histórico de pedidos con filtros, paginación y exportación a CSV o xlsx: el de un negocio
 * (panel del negocio, siempre el negocio del token) y el global de la administración.
 * El detalle es de solo lectura e incluye las incidencias del pedido.
 */
@Service
@Transactional(readOnly = true)
public class HistoricoPedidosService {

    /** Máximo de filas de una exportación: con más, hay que acotar el filtro (422). */
    public static final int MAX_FILAS_EXPORTACION = 10_000;

    private final PedidoRepository pedidos;
    private final IncidenciaRepository incidencias;
    private final NegocioActual negocioActual;
    private final ExportadorPedidos exportador;
    private final Clock clock;

    public HistoricoPedidosService(PedidoRepository pedidos, IncidenciaRepository incidencias,
                                   NegocioActual negocioActual, ExportadorPedidos exportador, Clock clock) {
        this.pedidos = pedidos;
        this.incidencias = incidencias;
        this.negocioActual = negocioActual;
        this.exportador = exportador;
        this.clock = clock;
    }

    // ---- Negocio ----

    public PaginaPedidosResponse buscarDelNegocio(UsuarioAutenticado usuario, FiltroPedidos filtro,
                                                  int pagina, int tamano, OrdenHistorico orden) {
        Long negocioId = negocioActual.id(usuario);
        return buscar(filtro.delNegocio(negocioId), pagina, tamano, orden);
    }

    /** Detalle de un pedido del negocio; el de otro negocio responde 404, como en el resto del panel. */
    public PedidoHistoricoDetalleResponse detalleDelNegocio(UsuarioAutenticado usuario, Long id) {
        Long negocioId = negocioActual.id(usuario);
        return pedidos.findConNegocioById(id)
                .filter(p -> p.getNegocio().getId().equals(negocioId))
                .map(this::detalle)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido no encontrado"));
    }

    public FicheroExportado exportarDelNegocio(UsuarioAutenticado usuario, FiltroPedidos filtro, OrdenHistorico orden,
                                               FormatoExportacion formato, ModoExportacion modo) {
        Negocio negocio = negocioActual.cargar(usuario);
        return exportar(filtro.delNegocio(negocio.getId()), orden, formato, modo, false,
                "pedidos-" + slug(negocio.getNombre()));
    }

    // ---- Administración ----

    public PaginaPedidosResponse buscarGlobal(FiltroPedidos filtro, int pagina, int tamano, OrdenHistorico orden) {
        return buscar(filtro, pagina, tamano, orden);
    }

    public FicheroExportado exportarGlobal(FiltroPedidos filtro, OrdenHistorico orden, FormatoExportacion formato,
                                           ModoExportacion modo) {
        return exportar(filtro, orden, formato, modo, true, "pedidos-delifast");
    }

    public PedidoHistoricoDetalleResponse detalleAdmin(Long id) {
        return pedidos.findConNegocioById(id)
                .map(this::detalle)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pedido no encontrado"));
    }

    // ---- Común ----

    private PaginaPedidosResponse buscar(FiltroPedidos filtro, int pagina, int tamano, OrdenHistorico orden) {
        Specification<Pedido> spec = especificacion(filtro);
        var resultado = pedidos.findAll(spec, PageRequest.of(pagina, tamano, sort(orden)))
                .map(PedidoHistoricoResponse::de);
        return PaginaPedidosResponse.de(resultado, pedidos.resumir(spec));
    }

    private PedidoHistoricoDetalleResponse detalle(Pedido pedido) {
        return PedidoHistoricoDetalleResponse.de(pedido, incidencias.dePedido(pedido.getId()));
    }

    private FicheroExportado exportar(FiltroPedidos filtro, OrdenHistorico orden, FormatoExportacion formato,
                                      ModoExportacion modo, boolean conNegocio, String nombre) {
        Specification<Pedido> spec = especificacion(filtro);
        long total = pedidos.count(spec);
        if (total > MAX_FILAS_EXPORTACION) {
            throw new ReglaNegocioException("La exportación tendría " + total + " pedidos y el máximo es "
                    + MAX_FILAS_EXPORTACION + ". Acota las fechas o los filtros.");
        }
        List<Pedido> lista = pedidos.findAll(spec, sort(orden));
        return exportador.exportar(lista, formato, modo == null ? ModoExportacion.PEDIDO : modo, conNegocio,
                nombre + "-" + LocalDate.now(clock));
    }

    private static Specification<Pedido> especificacion(FiltroPedidos filtro) {
        if (filtro.desde() != null && filtro.hasta() != null && filtro.desde().isAfter(filtro.hasta())) {
            throw new ValidacionException("hasta", "no puede ser anterior a desde");
        }
        return PedidoSpecs.de(filtro);
    }

    static Sort sort(OrdenHistorico orden) {
        Sort recientes = Sort.by(Sort.Order.desc("fechaCreacion"), Sort.Order.desc("id"));
        return switch (orden == null ? OrdenHistorico.FECHA_DESC : orden) {
            case FECHA_DESC -> recientes;
            case FECHA_ASC -> Sort.by(Sort.Order.asc("fechaCreacion"), Sort.Order.asc("id"));
            case TOTAL_DESC -> Sort.by(Sort.Order.desc("total")).and(recientes);
            case TOTAL_ASC -> Sort.by(Sort.Order.asc("total")).and(recientes);
        };
    }

    /** "Pizzería Lú" → "pizzeria-lu", para el nombre del fichero. */
    static String slug(String texto) {
        String sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        String slug = sinAcentos.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        return slug.isEmpty() ? "negocio" : slug;
    }
}
