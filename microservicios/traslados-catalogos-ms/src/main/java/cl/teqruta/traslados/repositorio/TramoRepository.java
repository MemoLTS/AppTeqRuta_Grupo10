package cl.teqruta.traslados.repositorio;

import cl.teqruta.traslados.modelo.Tramo;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TramoRepository extends JpaRepository<Tramo, Integer> {

    List<Tramo> findAllByOrderByIdAsc();

    boolean existsByOrigenIdOrDestinoId(Integer origenId, Integer destinoId);

    /** True si otro tramo (distinto de "id") ya une esas dos ubicaciones, en cualquier sentido. */
    @Query("select count(t) > 0 from Tramo t where t.id <> :id and "
            + "((t.origenId = :a and t.destinoId = :b) or (t.origenId = :b and t.destinoId = :a))")
    boolean existeTramoEntre(@Param("id") Integer id, @Param("a") Integer a, @Param("b") Integer b);
}
