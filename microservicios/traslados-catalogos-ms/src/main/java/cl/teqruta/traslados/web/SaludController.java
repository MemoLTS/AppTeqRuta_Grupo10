package cl.teqruta.traslados.web;

import cl.teqruta.traslados.servicio.CatalogoService;
import cl.teqruta.traslados.servicio.TrasladoService;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** GET /api/v1/salud (sin token): comprueba que el servicio y su base de datos responden. */
@RestController
@RequestMapping("/api/v1/salud")
public class SaludController {

    private final CatalogoService catalogos;
    private final TrasladoService traslados;

    public SaludController(CatalogoService catalogos, TrasladoService traslados) {
        this.catalogos = catalogos;
        this.traslados = traslados;
    }

    @GetMapping
    public Map<String, Object> salud() {
        return Map.of("ok", true, "servicio", "traslados-catalogos", "baseDatos", "h2",
                "registros", Map.of("ubicaciones", catalogos.contarUbicaciones(),
                        "tramos", catalogos.contarTramos(), "traslados", traslados.contar()));
    }
}
