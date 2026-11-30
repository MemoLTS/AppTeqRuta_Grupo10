package cl.teqruta.traslados.web;

import cl.teqruta.traslados.servicio.Guardado;
import cl.teqruta.traslados.servicio.TrasladoService;
import com.fasterxml.jackson.databind.JsonNode;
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

/** Endpoints de traslados: listar todos, listar los de un tecnico y PUT idempotente por (tecnicoId, idLocal). */
@RestController
@RequestMapping("/api/v1")
public class TrasladoController {

    private final TrasladoService servicio;

    public TrasladoController(TrasladoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/traslados")
    public List<JsonNode> traslados() {
        return servicio.listar();
    }

    @GetMapping("/tecnicos/{tecnicoId}/traslados")
    public List<JsonNode> trasladosDe(@PathVariable int tecnicoId) {
        return servicio.listarDe(tecnicoId);
    }

    @PutMapping("/tecnicos/{tecnicoId}/traslados/{idLocal}")
    public ResponseEntity<Map<String, Object>> guardar(@PathVariable int tecnicoId, @PathVariable int idLocal,
                                                       @RequestBody JsonNode cuerpo) {
        if (!cuerpo.isObject()) {
            throw new cl.teqruta.traslados.servicio.ReglaNegocioException("El cuerpo debe ser un objeto JSON");
        }
        Guardado<JsonNode> g = servicio.guardar(tecnicoId, idLocal, cuerpo);
        return ResponseEntity.status(g.creado() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(Map.of("idLocal", idLocal, "recibido", true));
    }
}
