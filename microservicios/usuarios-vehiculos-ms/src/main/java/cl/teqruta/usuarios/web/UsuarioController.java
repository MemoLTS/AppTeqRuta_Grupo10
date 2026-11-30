package cl.teqruta.usuarios.web;

import cl.teqruta.usuarios.modelo.UsuarioDto;
import cl.teqruta.usuarios.servicio.Guardado;
import cl.teqruta.usuarios.servicio.UsuarioService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints de usuarios: GET /usuarios, GET /usuarios/{id}, PUT /usuarios/{id} (crea o actualiza). */
@RestController
@RequestMapping("/api/v1/usuarios")
public class UsuarioController {

    private final UsuarioService servicio;

    public UsuarioController(UsuarioService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<UsuarioDto> listar() {
        return servicio.listar();
    }

    @GetMapping("/{id}")
    public UsuarioDto obtener(@PathVariable int id) {
        return servicio.obtener(id);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> guardar(@PathVariable int id, @RequestBody UsuarioDto cuerpo) {
        Guardado<UsuarioDto> g = servicio.guardar(id, cuerpo);
        return ResponseEntity.status(g.creado() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(Map.of("id", id, "recibido", true));
    }
}
