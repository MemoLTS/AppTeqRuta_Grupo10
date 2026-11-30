package cl.teqruta.usuarios.servicio;

import cl.teqruta.usuarios.modelo.Usuario;
import cl.teqruta.usuarios.modelo.UsuarioDto;
import cl.teqruta.usuarios.repositorio.UsuarioRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Logica de usuarios: validaciones de negocio y persistencia. Los usuarios no se borran: se desactivan. */
@Service
public class UsuarioService {

    public static final Set<String> ROLES = Set.of("ADMINISTRADOR", "JEFE_SERVICIO", "TECNICO", "CONDUCTOR", "GERENCIA_FINANZAS");

    private final UsuarioRepository usuarios;

    public UsuarioService(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public List<UsuarioDto> listar() {
        return usuarios.findAllByOrderByIdAsc().stream().map(UsuarioDto::de).toList();
    }

    @Transactional(readOnly = true)
    public UsuarioDto obtener(int id) {
        return usuarios.findById(id).map(UsuarioDto::de)
                .orElseThrow(() -> new NoEncontradoException("No existe el usuario " + id));
    }

    /** Crea o actualiza el usuario "idRuta" (idempotente: enviar dos veces lo mismo deja un solo registro). */
    @Transactional
    public Guardado<UsuarioDto> guardar(int idRuta, UsuarioDto d) {
        List<String> faltan = new ArrayList<>();
        if (d.id() == null) faltan.add("id");
        if (d.nombre() == null) faltan.add("nombre");
        if (d.correo() == null) faltan.add("correo");
        if (d.rol() == null) faltan.add("rol");
        if (!faltan.isEmpty()) {
            throw new ReglaNegocioException("Faltan campos: " + String.join(", ", faltan));
        }
        if (d.id() != idRuta) {
            throw new ReglaNegocioException("La ruta no coincide con el cuerpo");
        }
        if (!ROLES.contains(d.rol())) {
            throw new ReglaNegocioException("Rol no admitido: " + d.rol());
        }
        String nombre = d.nombre().trim();
        String correo = d.correo().trim();
        if (nombre.isEmpty() || !correo.contains("@")) {
            throw new ReglaNegocioException("Nombre o correo inválido");
        }
        if (usuarios.existsByCorreoIgnoreCaseAndIdNot(correo, idRuta)) {
            throw new ReglaNegocioException("El correo ya pertenece a otro usuario");
        }
        if (d.jefeId() != null) {
            if (!"TECNICO".equals(d.rol()) && !"CONDUCTOR".equals(d.rol())) {
                throw new ReglaNegocioException("Solo un técnico o conductor puede tener jefe");
            }
            Optional<Usuario> jefe = usuarios.findById(d.jefeId());
            if (jefe.isEmpty() || !"JEFE_SERVICIO".equals(jefe.get().getRol())) {
                throw new ReglaNegocioException("El jefe debe ser un usuario existente con rol JEFE_SERVICIO");
            }
        }

        Optional<Usuario> actual = usuarios.findById(idRuta);
        Usuario u = actual.orElseGet(Usuario::new);
        u.setId(idRuta);
        u.setNombre(nombre);
        u.setCorreo(correo);
        u.setRol(d.rol());
        u.setActivo(d.activo() == null || d.activo());
        u.setJefeId(d.jefeId());
        // Si llega sin clave se conserva la que ya tenia: un envio incompleto no borra una contrasena
        if (d.salt() != null && !d.salt().isEmpty()) u.setSalt(d.salt());
        if (d.hashClave() != null && !d.hashClave().isEmpty()) u.setHashClave(d.hashClave());
        usuarios.save(u);
        return new Guardado<>(UsuarioDto.de(u), actual.isPresent());
    }

    public long contar() {
        return usuarios.count();
    }
}
