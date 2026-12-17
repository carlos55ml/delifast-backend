package dev.carlosmoran.delifast.dto.negocio;

import dev.carlosmoran.delifast.domain.MetodoPago;
import dev.carlosmoran.delifast.dto.cliente.NuevoPedidoRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Cuerpo de POST /negocio/pedidos (N09, RF-32): pedido por teléfono o en mostrador, sin cuenta de
 * cliente. La localidad es siempre la del negocio y el código postal es opcional (la web ya no lo
 * pide). Precios y total los calcula el backend.
 */
public record NuevoPedidoNegocioRequest(
        @NotBlank @Size(max = 100) String nombreCliente,
        @NotBlank @Size(max = 20) @Pattern(regexp = "^[0-9+ ]{9,20}$", message = "no es un teléfono válido")
        String telefono,
        @NotBlank @Size(max = 200) String calle,
        @Pattern(regexp = "^\\d{5}$", message = "debe tener 5 dígitos") String codigoPostal,
        @Size(max = 200) String indicaciones,
        @NotNull MetodoPago metodoPago,
        @Size(max = 500) String nota,
        @NotEmpty @Size(max = 50) List<NuevoPedidoRequest.@Valid @NotNull Linea> lineas) {
}
