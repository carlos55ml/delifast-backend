package dev.carlosmoran.delifast.dto.admin;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Alta de un negocio con la cuenta de su dueño (POST /admin/negocios). La localidad va como
 * texto: si no existe todavía (mismo nombre y provincia), se da de alta con el negocio.
 */
public record AltaNegocioRequest(
        @NotBlank @Size(max = 100) String nombre,
        @NotBlank @Size(max = 100) String localidad,
        @NotBlank @Size(max = 100) String provincia,
        @NotBlank @Size(max = 200) String direccion,
        @NotBlank @Size(min = 9, max = 20) String telefono,
        @NotNull @Valid Dueno dueno) {

    @Schema(name = "AltaNegocioDueno")

    public record Dueno(
            @NotBlank @Size(max = 100) String nombre,
            @NotBlank @Email @Size(max = 254) String email) {
    }

    public DatosNegocioRequest datos() {
        return new DatosNegocioRequest(nombre, localidad, provincia, direccion, telefono);
    }
}
