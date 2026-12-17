package dev.carlosmoran.delifast.controller;

import dev.carlosmoran.delifast.domain.EstadoPedido;
import dev.carlosmoran.delifast.domain.MetodoPago;
import dev.carlosmoran.delifast.domain.OrigenPedido;
import dev.carlosmoran.delifast.dto.historico.FiltroPedidos;
import dev.carlosmoran.delifast.dto.historico.FormatoExportacion;
import dev.carlosmoran.delifast.dto.historico.OrdenHistorico;
import dev.carlosmoran.delifast.dto.historico.PaginaPedidosResponse;
import dev.carlosmoran.delifast.dto.historico.ModoExportacion;
import dev.carlosmoran.delifast.dto.historico.PedidoHistoricoDetalleResponse;
import dev.carlosmoran.delifast.security.UsuarioAutenticado;
import dev.carlosmoran.delifast.service.FicheroExportado;
import dev.carlosmoran.delifast.service.HistoricoPedidosService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Histórico de pedidos con filtros, paginación, detalle y exportación a CSV o xlsx:
 * el del negocio del token ({@code /negocio/historico}, rol NEGOCIO) y el de toda la plataforma
 * ({@code /admin/pedidos}, rol ADMINISTRADOR). Los roles los exige SecurityConfig por la ruta.
 */
@RestController
public class HistoricoPedidosController {

    private final HistoricoPedidosService servicio;

    public HistoricoPedidosController(HistoricoPedidosService servicio) {
        this.servicio = servicio;
    }

    // ---- Negocio ----

    @Operation(operationId = "listarHistoricoNegocio", summary = "Histórico de pedidos del negocio con filtros y paginación", tags = "Negocio · Histórico")
    @GetMapping("/negocio/historico")
    public PaginaPedidosResponse historicoNegocio(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) LocalDate desde,
            @RequestParam(required = false) LocalDate hasta,
            @RequestParam(required = false) List<EstadoPedido> estado,
            @RequestParam(required = false) OrigenPedido origen,
            @RequestParam(required = false) MetodoPago metodoPago,
            @RequestParam(required = false) UUID repartidorId,
            @RequestParam(required = false) @Size(max = 100) String texto,
            @RequestParam(defaultValue = "false") boolean soloAceptados,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int tamano,
            @RequestParam(defaultValue = "FECHA_DESC") OrdenHistorico orden) {
        FiltroPedidos filtro = new FiltroPedidos(desde, hasta, estado, origen, metodoPago, repartidorId, texto, null, null,
                soloAceptados);
        return servicio.buscarDelNegocio(UsuarioAutenticado.desde(jwt), filtro, pagina, tamano, orden);
    }

    @Operation(operationId = "obtenerPedidoHistoricoNegocio", summary = "Detalle de un pedido del histórico con cambios de estado e incidencias", tags = "Negocio · Histórico")
    @GetMapping("/negocio/historico/{id}")
    public PedidoHistoricoDetalleResponse pedidoHistorico(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return servicio.detalleDelNegocio(UsuarioAutenticado.desde(jwt), id);
    }

    @Operation(operationId = "exportarHistoricoNegocio", summary = "Exportar el histórico del negocio a CSV o xlsx", tags = "Negocio · Histórico")
    @ApiResponse(responseCode = "200", description = "Fichero para descargar", content = {
            @Content(mediaType = "text/csv", schema = @Schema(type = "string", format = "binary")),
            @Content(mediaType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    schema = @Schema(type = "string", format = "binary"))})
    @GetMapping("/negocio/historico/exportar")
    public ResponseEntity<byte[]> exportarNegocio(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam FormatoExportacion formato,
            @RequestParam(defaultValue = "PEDIDO") ModoExportacion modo,
            @RequestParam(required = false) LocalDate desde,
            @RequestParam(required = false) LocalDate hasta,
            @RequestParam(required = false) List<EstadoPedido> estado,
            @RequestParam(required = false) OrigenPedido origen,
            @RequestParam(required = false) MetodoPago metodoPago,
            @RequestParam(required = false) UUID repartidorId,
            @RequestParam(required = false) @Size(max = 100) String texto,
            @RequestParam(defaultValue = "false") boolean soloAceptados,
            @RequestParam(defaultValue = "FECHA_DESC") OrdenHistorico orden) {
        FiltroPedidos filtro = new FiltroPedidos(desde, hasta, estado, origen, metodoPago, repartidorId, texto, null, null,
                soloAceptados);
        return descarga(servicio.exportarDelNegocio(UsuarioAutenticado.desde(jwt), filtro, orden, formato, modo));
    }

    // ---- Administración ----

    @Operation(operationId = "listarPedidosAdmin", summary = "Histórico global de pedidos con filtros y paginación", tags = "Administración")
    @GetMapping("/admin/pedidos")
    public PaginaPedidosResponse historicoGlobal(
            @RequestParam(required = false) Long negocioId,
            @RequestParam(required = false) Long localidadId,
            @RequestParam(required = false) LocalDate desde,
            @RequestParam(required = false) LocalDate hasta,
            @RequestParam(required = false) List<EstadoPedido> estado,
            @RequestParam(required = false) OrigenPedido origen,
            @RequestParam(required = false) MetodoPago metodoPago,
            @RequestParam(required = false) UUID repartidorId,
            @RequestParam(required = false) @Size(max = 100) String texto,
            @RequestParam(defaultValue = "false") boolean soloAceptados,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int tamano,
            @RequestParam(defaultValue = "FECHA_DESC") OrdenHistorico orden) {
        FiltroPedidos filtro = new FiltroPedidos(desde, hasta, estado, origen, metodoPago, repartidorId, texto,
                negocioId, localidadId, soloAceptados);
        return servicio.buscarGlobal(filtro, pagina, tamano, orden);
    }

    @Operation(operationId = "exportarPedidosAdmin", summary = "Exportar el histórico global a CSV o xlsx", tags = "Administración")
    @ApiResponse(responseCode = "200", description = "Fichero para descargar", content = {
            @Content(mediaType = "text/csv", schema = @Schema(type = "string", format = "binary")),
            @Content(mediaType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    schema = @Schema(type = "string", format = "binary"))})
    @GetMapping("/admin/pedidos/exportar")
    public ResponseEntity<byte[]> exportarGlobal(
            @RequestParam FormatoExportacion formato,
            @RequestParam(defaultValue = "PEDIDO") ModoExportacion modo,
            @RequestParam(required = false) Long negocioId,
            @RequestParam(required = false) Long localidadId,
            @RequestParam(required = false) LocalDate desde,
            @RequestParam(required = false) LocalDate hasta,
            @RequestParam(required = false) List<EstadoPedido> estado,
            @RequestParam(required = false) OrigenPedido origen,
            @RequestParam(required = false) MetodoPago metodoPago,
            @RequestParam(required = false) UUID repartidorId,
            @RequestParam(required = false) @Size(max = 100) String texto,
            @RequestParam(defaultValue = "false") boolean soloAceptados,
            @RequestParam(defaultValue = "FECHA_DESC") OrdenHistorico orden) {
        FiltroPedidos filtro = new FiltroPedidos(desde, hasta, estado, origen, metodoPago, repartidorId, texto,
                negocioId, localidadId, soloAceptados);
        return descarga(servicio.exportarGlobal(filtro, orden, formato, modo));
    }

    @Operation(operationId = "obtenerPedidoAdmin", summary = "Detalle de cualquier pedido con su negocio, cambios de estado e incidencias", tags = "Administración")
    @GetMapping("/admin/pedidos/{id}")
    public PedidoHistoricoDetalleResponse pedidoAdmin(@PathVariable Long id) {
        return servicio.detalleAdmin(id);
    }

    /** Respuesta de descarga: Content-Disposition attachment con el nombre del fichero. */
    private static ResponseEntity<byte[]> descarga(FicheroExportado fichero) {
        return ResponseEntity.ok()
                .contentType(fichero.tipo())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(fichero.nombre(), StandardCharsets.UTF_8).build().toString())
                .body(fichero.contenido());
    }
}
