package cl.teqruta.usuarios.web;

import cl.teqruta.usuarios.modelo.VehiculoDto;
import cl.teqruta.usuarios.servicio.Guardado;
import cl.teqruta.usuarios.servicio.VehiculoService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints de vehiculos: listar, obtener, buscar por patente, crear/actualizar (PUT) y eliminar. */
@RestController
@RequestMapping("/api/v1/vehiculos")
public class VehiculoController {

    private final VehiculoService servicio;

    public VehiculoController(VehiculoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    public List<VehiculoDto> listar() {
        return servicio.listar();
    }

    @GetMapping("/{id}")
    public VehiculoDto obtener(@PathVariable int id) {
        return servicio.obtener(id);
    }

    @GetMapping("/patente/{patente}")
    public VehiculoDto porPatente(@PathVariable String patente) {
        return servicio.porPatente(patente);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> guardar(@PathVariable int id, @RequestBody VehiculoDto cuerpo) {
        Guardado<VehiculoDto> g = servicio.guardar(id, cuerpo);
        return ResponseEntity.status(g.creado() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(Map.of("id", id, "recibido", true));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable int id) {
        servicio.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
