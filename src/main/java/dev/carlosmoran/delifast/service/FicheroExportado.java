package dev.carlosmoran.delifast.service;

import org.springframework.http.MediaType;

/** Fichero generado para descargar: nombre sugerido, tipo y contenido. */
public record FicheroExportado(String nombre, MediaType tipo, byte[] contenido) {
}
