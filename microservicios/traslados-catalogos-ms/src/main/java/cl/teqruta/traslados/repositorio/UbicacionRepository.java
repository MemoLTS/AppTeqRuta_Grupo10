package cl.teqruta.traslados.repositorio;

import cl.teqruta.traslados.modelo.Ubicacion;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UbicacionRepository extends JpaRepository<Ubicacion, Integer> {
    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Integer id);
    List<Ubicacion> findAllByOrderByIdAsc();
}
