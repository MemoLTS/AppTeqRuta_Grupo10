package cl.teqruta.traslados.web;

import cl.teqruta.traslados.modelo.TramoDto;
import cl.teqruta.traslados.modelo.UbicacionDto;
import cl.teqruta.traslados.servicio.CatalogoService;
import cl.teqruta.traslados.servicio.Guardado;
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

/** Endpoints de catalogos: ubicaciones y tramos (listar, obtener, crear/actualizar con PUT y eliminar). */
@RestController
@RequestMapping("/api/v1")
public class CatalogoController {

    private final CatalogoService servicio;

    public CatalogoController(CatalogoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping("/ubicaciones")
    public List<UbicacionDto> ubicaciones() {
        return servicio.listarUbicaciones();
    }

    @GetMapping("/ubicaciones/{id}")
    public UbicacionDto ubicacion(@PathVariable int id) {
        return servicio.obtenerUbicacion(id);
    }

    @PutMapping("/ubicaciones/{id}")
    public ResponseEntity<Map<String, Object>> guardarUbicacion(@PathVariable int id, @RequestBody UbicacionDto cuerpo) {
        Guardado<UbicacionDto> g = servicio.guardarUbicacion(id, cuerpo);
        return respuesta(id, g.creado());
    }

    @DeleteMapping("/ubicaciones/{id}")
    public ResponseEntity<Void> eliminarUbicacion(@PathVariable int id) {
        servicio.eliminarUbicacion(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/tramos")
    public List<TramoDto> tramos() {
        return servicio.listarTramos();
    }

    @GetMapping("/tramos/{id}")
    public TramoDto tramo(@PathVariable int id) {
        return servicio.obtenerTramo(id);
    }

    @PutMapping("/tramos/{id}")
    public ResponseEntity<Map<String, Object>> guardarTramo(@PathVariable int id, @RequestBody TramoDto cuerpo) {
        Guardado<TramoDto> g = servicio.guardarTramo(id, cuerpo);
        return respuesta(id, g.creado());
    }

    @DeleteMapping("/tramos/{id}")
    public ResponseEntity<Void> eliminarTramo(@PathVariable int id) {
        servicio.eliminarTramo(id);
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<Map<String, Object>> respuesta(int id, boolean creado) {
        return ResponseEntity.status(creado ? HttpStatus.CREATED : HttpStatus.OK)
                .body(Map.of("id", id, "recibido", true));
    }
}
