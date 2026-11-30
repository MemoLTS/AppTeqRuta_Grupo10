package cl.teqruta.usuarios.repositorio;

import cl.teqruta.usuarios.modelo.Vehiculo;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VehiculoRepository extends JpaRepository<Vehiculo, Integer> {

    Optional<Vehiculo> findByPatente(String patente);

    /** True si otro vehiculo (distinto de "id") ya tiene esa patente. */
    boolean existsByPatenteAndIdNot(String patente, Integer id);

    List<Vehiculo> findAllByOrderByIdAsc();
}
