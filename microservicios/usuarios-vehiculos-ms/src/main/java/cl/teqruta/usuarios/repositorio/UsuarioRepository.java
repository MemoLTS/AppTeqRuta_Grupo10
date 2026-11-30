package cl.teqruta.usuarios.repositorio;

import cl.teqruta.usuarios.modelo.Usuario;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {

    /** True si otro usuario (distinto de "id") ya usa ese correo, sin distinguir mayusculas. */
    boolean existsByCorreoIgnoreCaseAndIdNot(String correo, Integer id);

    List<Usuario> findAllByOrderByIdAsc();
}
