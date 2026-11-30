package cl.teqruta.traslados.servicio;

import cl.teqruta.traslados.modelo.Tramo;
import cl.teqruta.traslados.modelo.TramoDto;
import cl.teqruta.traslados.modelo.Ubicacion;
import cl.teqruta.traslados.modelo.UbicacionDto;
import cl.teqruta.traslados.repositorio.TramoRepository;
import cl.teqruta.traslados.repositorio.TrasladoRepository;
import cl.teqruta.traslados.repositorio.UbicacionRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Catalogos oficiales: ubicaciones y tramos (distancia y peaje). Las reglas son las mismas que valida la app. */
@Service
public class CatalogoService {

    public static final Set<String> TIPOS_UBICACION = Set.of("SEDE", "CLIENTE");
    public static final double MAX_KM = 1500.0;
    public static final int MAX_PEAJE = 200_000;

    private final UbicacionRepository ubicaciones;
    private final TramoRepository tramos;
    private final TrasladoRepository traslados;

    public CatalogoService(UbicacionRepository ubicaciones, TramoRepository tramos, TrasladoRepository traslados) {
        this.ubicaciones = ubicaciones;
        this.tramos = tramos;
        this.traslados = traslados;
    }

    // ---------- Ubicaciones ----------

    @Transactional(readOnly = true)
    public List<UbicacionDto> listarUbicaciones() {
        return ubicaciones.findAllByOrderByIdAsc().stream().map(UbicacionDto::de).toList();
    }

    @Transactional(readOnly = true)
    public UbicacionDto obtenerUbicacion(int id) {
        return ubicaciones.findById(id).map(UbicacionDto::de)
                .orElseThrow(() -> new NoEncontradoException("No existe la ubicación " + id));
    }

    @Transactional
    public Guardado<UbicacionDto> guardarUbicacion(int idRuta, UbicacionDto d) {
        List<String> faltan = new ArrayList<>();
        if (d.id() == null) faltan.add("id");
        if (d.nombre() == null) faltan.add("nombre");
        if (d.ciudad() == null) faltan.add("ciudad");
        if (d.direccion() == null) faltan.add("direccion");
        if (d.tipo() == null) faltan.add("tipo");
        if (!faltan.isEmpty()) {
            throw new ReglaNegocioException("Faltan campos: " + String.join(", ", faltan));
        }
        if (d.id() != idRuta) {
            throw new ReglaNegocioException("La ruta no coincide con el cuerpo");
        }
        if (!TIPOS_UBICACION.contains(d.tipo())) {
            throw new ReglaNegocioException("Tipo de ubicación no admitido: " + d.tipo());
        }
        String nombre = d.nombre().trim();
        String ciudad = d.ciudad().trim();
        String direccion = d.direccion().trim();
        if (nombre.length() < 3) {
            throw new ReglaNegocioException("El nombre debe tener al menos 3 caracteres");
        }
        if (ciudad.isEmpty()) {
            throw new ReglaNegocioException("La ciudad es obligatoria");
        }
        if (direccion.length() < 5) {
            throw new ReglaNegocioException("La dirección debe tener al menos 5 caracteres");
        }
        if (ubicaciones.existsByNombreIgnoreCaseAndIdNot(nombre, idRuta)) {
            throw new ReglaNegocioException("Ya existe una ubicación con este nombre");
        }

        Optional<Ubicacion> actual = ubicaciones.findById(idRuta);
        Ubicacion u = actual.orElseGet(Ubicacion::new);
        u.setId(idRuta);
        u.setNombre(nombre);
        u.setCiudad(ciudad);
        u.setDireccion(direccion);
        u.setTipo(d.tipo());
        u.setActiva(d.activa() == null || d.activa());
        ubicaciones.save(u);
        return new Guardado<>(UbicacionDto.de(u), actual.isPresent());
    }

    /** Elimina una ubicacion que ningun tramo ni traslado use; si esta en uso hay que desactivarla. */
    @Transactional
    public void eliminarUbicacion(int id) {
        if (!ubicaciones.existsById(id)) {
            throw new NoEncontradoException("No existe la ubicación " + id);
        }
        if (tramos.existsByOrigenIdOrDestinoId(id, id) || traslados.existsByOrigenIdOrDestinoId(id, id)) {
            throw new ReglaNegocioException("La ubicación está en uso por tramos o traslados; desactívala en vez de eliminarla");
        }
        ubicaciones.deleteById(id);
    }

    // ---------- Tramos ----------

    @Transactional(readOnly = true)
    public List<TramoDto> listarTramos() {
        return tramos.findAllByOrderByIdAsc().stream().map(TramoDto::de).toList();
    }

    @Transactional(readOnly = true)
    public TramoDto obtenerTramo(int id) {
        return tramos.findById(id).map(TramoDto::de)
                .orElseThrow(() -> new NoEncontradoException("No existe el tramo " + id));
    }

    @Transactional
    public Guardado<TramoDto> guardarTramo(int idRuta, TramoDto d) {
        List<String> faltan = new ArrayList<>();
        if (d.id() == null) faltan.add("id");
        if (d.origenId() == null) faltan.add("origenId");
        if (d.destinoId() == null) faltan.add("destinoId");
        if (d.distanciaKm() == null) faltan.add("distanciaKm");
        if (!faltan.isEmpty()) {
            throw new ReglaNegocioException("Faltan campos: " + String.join(", ", faltan));
        }
        if (d.id() != idRuta) {
            throw new ReglaNegocioException("La ruta no coincide con el cuerpo");
        }
        if (d.origenId().equals(d.destinoId())) {
            throw new ReglaNegocioException("El destino debe ser distinto del origen");
        }
        if (!ubicaciones.existsById(d.origenId()) || !ubicaciones.existsById(d.destinoId())) {
            throw new ReglaNegocioException("El origen y el destino deben ser ubicaciones existentes");
        }
        if (d.distanciaKm() <= 0 || d.distanciaKm() > MAX_KM) {
            throw new ReglaNegocioException("La distancia debe ser mayor a 0 y hasta 1.500 km");
        }
        int peaje = d.peajeClp() == null ? 0 : d.peajeClp();
        if (peaje < 0 || peaje > MAX_PEAJE) {
            throw new ReglaNegocioException("El peaje debe estar entre $0 y $200.000");
        }
        if (tramos.existeTramoEntre(idRuta, d.origenId(), d.destinoId())) {
            throw new ReglaNegocioException("Ya existe un tramo entre estas dos ubicaciones");
        }

        Optional<Tramo> actual = tramos.findById(idRuta);
        Tramo t = actual.orElseGet(Tramo::new);
        t.setId(idRuta);
        t.setOrigenId(d.origenId());
        t.setDestinoId(d.destinoId());
        t.setDistanciaKm(d.distanciaKm());
        t.setPeajeClp(peaje);
        t.setActivo(d.activo() == null || d.activo());
        tramos.save(t);
        return new Guardado<>(TramoDto.de(t), actual.isPresent());
    }

    @Transactional
    public void eliminarTramo(int id) {
        if (!tramos.existsById(id)) {
            throw new NoEncontradoException("No existe el tramo " + id);
        }
        tramos.deleteById(id);
    }

    public long contarUbicaciones() { return ubicaciones.count(); }
    public long contarTramos() { return tramos.count(); }
}
