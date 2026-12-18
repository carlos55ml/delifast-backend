package dev.carlosmoran.delifast.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.carlosmoran.delifast.domain.Localidad;
import dev.carlosmoran.delifast.domain.Negocio;
import dev.carlosmoran.delifast.domain.Pedido;
import dev.carlosmoran.delifast.domain.Rol;
import dev.carlosmoran.delifast.dto.historico.FiltroPedidos;
import dev.carlosmoran.delifast.dto.historico.FormatoExportacion;
import dev.carlosmoran.delifast.dto.historico.ModoExportacion;
import dev.carlosmoran.delifast.dto.historico.OrdenHistorico;
import dev.carlosmoran.delifast.dto.historico.ResumenHistorico;
import dev.carlosmoran.delifast.exception.RecursoNoEncontradoException;
import dev.carlosmoran.delifast.exception.ReglaNegocioException;
import dev.carlosmoran.delifast.exception.ValidacionException;
import dev.carlosmoran.delifast.repository.IncidenciaRepository;
import dev.carlosmoran.delifast.repository.NegocioRepository;
import dev.carlosmoran.delifast.repository.PedidoRepository;
import dev.carlosmoran.delifast.security.UsuarioAutenticado;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

/** Reglas del servicio; los filtros SQL (PedidoSpecs) se probaron contra PostgreSQL 16. */
class HistoricoPedidosServiceTest {

    private static final UsuarioAutenticado GESTOR = new UsuarioAutenticado(UUID.randomUUID(), Rol.NEGOCIO, 7L, false);
    private static final FiltroPedidos SIN_FILTROS = new FiltroPedidos(null, null, null, null, null, null, null, null, null);

    private final NegocioRepository negocios = mock(NegocioRepository.class);
    private final PedidoRepository pedidos = mock(PedidoRepository.class);
    private final IncidenciaRepository incidencias = mock(IncidenciaRepository.class);
    private final ExportadorPedidos exportador = mock(ExportadorPedidos.class);
    private final HistoricoPedidosService servicio = new HistoricoPedidosService(pedidos, incidencias, new NegocioActual(negocios),
            exportador, Clock.fixed(Instant.parse("2026-12-17T10:00:00Z"), ZoneId.of("UTC")));

    private Negocio sirena;

    @BeforeEach
    void preparar() {
        sirena = new Negocio(new Localidad("Osuna", "Sevilla"), "Heladería La Sirena", "955000000", "C/ A");
        ReflectionTestUtils.setField(sirena, "id", 7L);
        when(negocios.findById(7L)).thenReturn(Optional.of(sirena));
    }

    @Test
    @SuppressWarnings("unchecked")
    void paginaConResumenYOrdenPorDefecto() {
        when(pedidos.findAll(any(Specification.class), any(Pageable.class)))
                .thenAnswer(i -> new PageImpl<Pedido>(List.of(), i.getArgument(1), 45));
        when(pedidos.resumir(any())).thenReturn(new ResumenHistorico(45, 40, 5, 38, new BigDecimal("812.30"), new BigDecimal("500.00"), new BigDecimal("312.30"), new BigDecimal("21.38"), 3));

        var pagina = servicio.buscarDelNegocio(GESTOR, SIN_FILTROS, 2, 20, OrdenHistorico.FECHA_DESC);

        assertThat(pagina.pagina()).isEqualTo(2);
        assertThat(pagina.totalElementos()).isEqualTo(45);
        assertThat(pagina.totalPaginas()).isEqualTo(3);
        assertThat(pagina.resumen().facturado()).isEqualByComparingTo("812.30");
        verify(pedidos).findAll(any(Specification.class),
                eq(PageRequest.of(2, 20, Sort.by(Sort.Order.desc("fechaCreacion"), Sort.Order.desc("id")))));
    }

    @Test
    void negocioSuspendidoNoVeSuHistorico() {
        ReflectionTestUtils.setField(sirena, "activo", false);

        assertThatThrownBy(() -> servicio.buscarDelNegocio(GESTOR, SIN_FILTROS, 0, 20, null))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void desdePosteriorAHastaEs400() {
        var filtro = new FiltroPedidos(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1),
                null, null, null, null, null, null, null);

        assertThatThrownBy(() -> servicio.buscarGlobal(filtro, 0, 20, null))
                .isInstanceOf(ValidacionException.class)
                .extracting("errores").asList().containsExactly("hasta: no puede ser anterior a desde");
    }

    @Test
    @SuppressWarnings("unchecked")
    void exportacionDemasiadoGrandeEs422() {
        when(pedidos.count(any(Specification.class))).thenReturn(10_001L);

        assertThatThrownBy(() -> servicio.exportarGlobal(SIN_FILTROS, null, FormatoExportacion.XLSX, ModoExportacion.PEDIDO))
                .isInstanceOf(ReglaNegocioException.class)
                .hasMessageContaining("10001");
        verify(pedidos, never()).findAll(any(Specification.class), any(Sort.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void exportacionDelNegocioConNombreDeFichero() {
        when(pedidos.count(any(Specification.class))).thenReturn(3L);
        when(pedidos.findAll(any(Specification.class), any(Sort.class))).thenReturn(List.of());
        FicheroExportado fichero = new FicheroExportado("x.csv", ExportadorPedidos.CSV, new byte[0]);
        when(exportador.exportar(any(), any(), any(), anyBoolean(), any())).thenReturn(fichero);

        servicio.exportarDelNegocio(GESTOR, SIN_FILTROS, OrdenHistorico.TOTAL_DESC, FormatoExportacion.CSV, null);

        verify(exportador).exportar(List.of(), FormatoExportacion.CSV, ModoExportacion.PEDIDO, false,
                "pedidos-heladeria-la-sirena-2026-12-17");
    }

    @Test
    void elNegocioNoVeElDetalleDeUnPedidoDeOtroNegocio() {
        Negocio otro = new Negocio(new Localidad("Écija", "Sevilla"), "Otro", "955111111", "C/ B");
        ReflectionTestUtils.setField(otro, "id", 8L);
        Pedido ajeno = mock(Pedido.class);
        when(ajeno.getNegocio()).thenReturn(otro);
        when(pedidos.findConNegocioById(50L)).thenReturn(Optional.of(ajeno));

        assertThatThrownBy(() -> servicio.detalleDelNegocio(GESTOR, 50L)).isInstanceOf(RecursoNoEncontradoException.class);
        verify(incidencias, never()).dePedido(any());
    }

    @Test
    void detalleAdminDeUnPedidoQueNoExisteEs404() {
        when(pedidos.findConNegocioById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.detalleAdmin(99L)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void ordenes() {
        assertThat(HistoricoPedidosService.sort(OrdenHistorico.TOTAL_ASC).toList())
                .extracting(Sort.Order::getProperty).containsExactly("total", "fechaCreacion", "id");
        assertThat(HistoricoPedidosService.sort(OrdenHistorico.FECHA_ASC).getOrderFor("fechaCreacion").isAscending()).isTrue();
    }

    @Test
    void slug() {
        assertThat(HistoricoPedidosService.slug("Pizzería Lú & Co.")).isEqualTo("pizzeria-lu-co");
        assertThat(HistoricoPedidosService.slug("¡¡!!")).isEqualTo("negocio");
    }
}
