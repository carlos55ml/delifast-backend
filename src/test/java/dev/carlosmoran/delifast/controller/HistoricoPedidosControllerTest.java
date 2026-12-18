package dev.carlosmoran.delifast.controller;

import static dev.carlosmoran.delifast.support.SeguridadTest.admin;
import static dev.carlosmoran.delifast.support.SeguridadTest.gestor;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.carlosmoran.delifast.domain.EstadoIncidencia;
import dev.carlosmoran.delifast.domain.EstadoPedido;
import dev.carlosmoran.delifast.domain.MetodoPago;
import dev.carlosmoran.delifast.domain.OrigenIncidencia;
import dev.carlosmoran.delifast.domain.OrigenPedido;
import dev.carlosmoran.delifast.domain.TipoIncidencia;
import dev.carlosmoran.delifast.dto.historico.FiltroPedidos;
import dev.carlosmoran.delifast.dto.historico.FormatoExportacion;
import dev.carlosmoran.delifast.dto.historico.ModoExportacion;
import dev.carlosmoran.delifast.dto.historico.OrdenHistorico;
import dev.carlosmoran.delifast.dto.historico.PaginaPedidosResponse;
import dev.carlosmoran.delifast.dto.historico.PedidoHistoricoDetalleResponse;
import dev.carlosmoran.delifast.dto.historico.PedidoHistoricoResponse;
import dev.carlosmoran.delifast.dto.historico.ResumenHistorico;
import dev.carlosmoran.delifast.service.ExportadorPedidos;
import dev.carlosmoran.delifast.service.FicheroExportado;
import dev.carlosmoran.delifast.service.HistoricoPedidosService;
import dev.carlosmoran.delifast.support.SeguridadTest.ConSeguridad;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(HistoricoPedidosController.class)
@ConSeguridad
class HistoricoPedidosControllerTest {

    private static final PaginaPedidosResponse PAGINA = new PaginaPedidosResponse(List.of(
            new PedidoHistoricoResponse(43L, "DF-001043", OffsetDateTime.parse("2026-12-01T12:10:00Z"),
                    EstadoPedido.ENTREGADO, OrigenPedido.APP,
                    new PedidoHistoricoResponse.NegocioRef(7L, "Heladería La Sirena", "Osuna"),
                    "Antonio", "612345678", MetodoPago.EFECTIVO, 3, new BigDecimal("12.50"), "Marta",
                    OffsetDateTime.parse("2026-12-01T12:45:00Z"))),
            0, 20, 1, 1, new ResumenHistorico(1, 1, 0, 1, new BigDecimal("12.50"), BigDecimal.ZERO, new BigDecimal("12.50"), new BigDecimal("12.50"), 0));

    @Autowired
    MockMvc mvc;

    @MockitoBean
    HistoricoPedidosService servicio;

    @Test
    void historicoDelNegocioConFiltros() throws Exception {
        FiltroPedidos esperado = new FiltroPedidos(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31),
                List.of(EstadoPedido.ENTREGADO, EstadoPedido.RECHAZADO), OrigenPedido.NEGOCIO, MetodoPago.TARJETA,
                null, "DF-00", null, null);
        when(servicio.buscarDelNegocio(any(), eq(esperado), eq(1), eq(50), eq(OrdenHistorico.TOTAL_DESC)))
                .thenReturn(PAGINA);

        mvc.perform(get("/negocio/historico?desde=2026-12-01&hasta=2026-12-31&estado=ENTREGADO&estado=RECHAZADO"
                        + "&origen=NEGOCIO&metodoPago=TARJETA&texto=DF-00&pagina=1&tamano=50&orden=TOTAL_DESC")
                        .with(gestor(7)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].codigo").value("DF-001043"))
                .andExpect(jsonPath("$.contenido[0].negocio.localidad").value("Osuna"))
                .andExpect(jsonPath("$.contenido[0].unidades").value(3))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.resumen.facturado").value(12.5))
                .andExpect(jsonPath("$.resumen.facturadoTarjeta").value(12.5))
                .andExpect(jsonPath("$.resumen.pedidosNegocio").value(0));
    }

    @Test
    void valoresPorDefecto() throws Exception {
        FiltroPedidos vacio = new FiltroPedidos(null, null, null, null, null, null, null, null, null);
        when(servicio.buscarDelNegocio(any(), eq(vacio), eq(0), eq(20), eq(OrdenHistorico.FECHA_DESC))).thenReturn(PAGINA);

        mvc.perform(get("/negocio/historico").with(gestor(7))).andExpect(status().isOk());
    }

    @Test
    void soloAceptadosLlegaAlFiltro() throws Exception {
        FiltroPedidos esperado = new FiltroPedidos(null, null, null, null, null, null, null, null, null, true);
        when(servicio.buscarDelNegocio(any(), eq(esperado), eq(0), eq(20), eq(OrdenHistorico.FECHA_DESC))).thenReturn(PAGINA);

        mvc.perform(get("/negocio/historico?soloAceptados=true").with(gestor(7))).andExpect(status().isOk());
        verify(servicio).buscarDelNegocio(any(), eq(esperado), eq(0), eq(20), eq(OrdenHistorico.FECHA_DESC));
    }

    @Test
    void tamanoMayorDe100Es400() throws Exception {
        mvc.perform(get("/negocio/historico?tamano=101").with(gestor(7)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0]").value(startsWith("tamano: ")));
    }

    @Test
    void fechaMalEscritaEs400() throws Exception {
        mvc.perform(get("/negocio/historico?desde=01/12/2026").with(gestor(7)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0]").value("desde: valor no válido"));
    }

    @Test
    void elNegocioNoVeElHistoricoGlobal() throws Exception {
        mvc.perform(get("/admin/pedidos").with(gestor(7))).andExpect(status().isForbidden());
        mvc.perform(get("/negocio/historico").with(admin())).andExpect(status().isForbidden());
    }

    @Test
    void historicoGlobalPorNegocioYLocalidad() throws Exception {
        FiltroPedidos esperado = new FiltroPedidos(null, null, null, null, null, null, null, 7L, 3L);
        when(servicio.buscarGlobal(esperado, 0, 20, OrdenHistorico.FECHA_DESC)).thenReturn(PAGINA);

        mvc.perform(get("/admin/pedidos?negocioId=7&localidadId=3").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenido[0].negocio.nombre").value("Heladería La Sirena"));
    }

    @Test
    void exportarCsvDelNegocio() throws Exception {
        when(servicio.exportarDelNegocio(any(), any(), eq(OrdenHistorico.FECHA_DESC), eq(FormatoExportacion.CSV),
                eq(ModoExportacion.PEDIDO)))
                .thenReturn(new FicheroExportado("pedidos-heladeria-la-sirena-2026-12-17.csv", ExportadorPedidos.CSV,
                        "Código;Fecha\n".getBytes(StandardCharsets.UTF_8)));

        mvc.perform(get("/negocio/historico/exportar?formato=CSV").with(gestor(7))
                        .header("Origin", "http://localhost:3000"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Expose-Headers", containsString("Content-Disposition")))
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"pedidos-heladeria-la-sirena-2026-12-17.csv\"; "
                                + "filename*=UTF-8''pedidos-heladeria-la-sirena-2026-12-17.csv"))
                .andExpect(content().bytes("Código;Fecha\n".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void detalleDelNegocioConIncidencias() throws Exception {
        when(servicio.detalleDelNegocio(any(), eq(43L))).thenReturn(new PedidoHistoricoDetalleResponse(
                new PedidoHistoricoDetalleResponse.NegocioPedido(7L, "Heladería La Sirena", "Osuna", "955000000"),
                null,
                List.of(new PedidoHistoricoDetalleResponse.IncidenciaPedido(4L, TipoIncidencia.RETRASO,
                        EstadoIncidencia.RESUELTA, OrigenIncidencia.CLIENTE, "Lleva una hora", "Perdón", "Antonio",
                        OffsetDateTime.parse("2026-12-01T13:00:00Z"), OffsetDateTime.parse("2026-12-01T13:30:00Z")))));

        mvc.perform(get("/negocio/historico/43").with(gestor(7)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.negocio.nombre").value("Heladería La Sirena"))
                .andExpect(jsonPath("$.incidencias[0].autor").value("Antonio"));
    }

    @Test
    void exportarSinFormatoEs400() throws Exception {
        mvc.perform(get("/admin/pedidos/exportar").with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0]").value("formato: es obligatorio"));
    }

    @Test
    void exportarXlsxGlobal() throws Exception {
        when(servicio.exportarGlobal(any(), eq(OrdenHistorico.FECHA_DESC), eq(FormatoExportacion.XLSX), eq(ModoExportacion.PRODUCTO)))
                .thenReturn(new FicheroExportado("pedidos-delifast-2026-12-17.xlsx", ExportadorPedidos.XLSX, new byte[]{1}));

        mvc.perform(get("/admin/pedidos/exportar?formato=XLSX&modo=PRODUCTO").with(admin()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        verify(servicio).exportarGlobal(any(), eq(OrdenHistorico.FECHA_DESC), eq(FormatoExportacion.XLSX), eq(ModoExportacion.PRODUCTO));
    }
}
