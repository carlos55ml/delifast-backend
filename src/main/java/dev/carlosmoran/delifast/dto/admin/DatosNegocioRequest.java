package dev.carlosmoran.delifast.dto.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Datos básicos de un negocio que corrige el administrador (PUT /admin/negocios/{id}).
 * Localidad y provincia van como texto; si la localidad no existe, se crea.
 */
public record DatosNegocioRequest(
        @NotBlank @Size(max = 100) String nombre,
        @NotBlank @Size(max = 100) String localidad,
        @NotBlank @Size(max = 100) String provincia,
        @NotBlank @Size(max = 200) String direccion,
        @NotBlank @Size(min = 9, max = 20) String telefono) {
}
