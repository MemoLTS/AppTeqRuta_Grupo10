package cl.teqruta.usuarios.web;

import cl.teqruta.usuarios.servicio.UsuarioService;
import cl.teqruta.usuarios.servicio.VehiculoService;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** GET /api/v1/salud (sin token): comprueba que el servicio y su base de datos responden. */
@RestController
@RequestMapping("/api/v1/salud")
public class SaludController {

    private final UsuarioService usuarios;
    private final VehiculoService vehiculos;

    public SaludController(UsuarioService usuarios, VehiculoService vehiculos) {
        this.usuarios = usuarios;
        this.vehiculos = vehiculos;
    }

    @GetMapping
    public Map<String, Object> salud() {
        return Map.of("ok", true, "servicio", "usuarios-vehiculos", "baseDatos", "h2",
                "registros", Map.of("usuarios", usuarios.contar(), "vehiculos", vehiculos.contar()));
    }
}
