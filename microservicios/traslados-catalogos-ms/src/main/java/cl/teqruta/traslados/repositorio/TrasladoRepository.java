package cl.teqruta.traslados.repositorio;

import cl.teqruta.traslados.modelo.Traslado;
import cl.teqruta.traslados.modelo.TrasladoId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TrasladoRepository extends JpaRepository<Traslado, TrasladoId> {
    List<Traslado> findAllByOrderByTecnicoIdAscIdLocalAsc();
    boolean existsByOrigenIdOrDestinoId(Integer origenId, Integer destinoId);
}
