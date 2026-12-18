package dev.carlosmoran.delifast.repository;

import dev.carlosmoran.delifast.domain.Localidad;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LocalidadRepository extends JpaRepository<Localidad, Long> {

    List<Localidad> findAllByOrderByNombreAsc();

    /** Sin distinguir mayúsculas: "osuna" y "Osuna" son la misma localidad. */
    Optional<Localidad> findFirstByNombreIgnoreCaseAndProvinciaIgnoreCase(String nombre, String provincia);
}
