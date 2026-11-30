package cl.teqruta.usuarios.servicio;

import cl.teqruta.usuarios.modelo.Usuario;
import cl.teqruta.usuarios.modelo.Vehiculo;
import cl.teqruta.usuarios.modelo.VehiculoDto;
import cl.teqruta.usuarios.repositorio.UsuarioRepository;
import cl.teqruta.usuarios.repositorio.VehiculoRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Logica de vehiculos: pertenecen a un usuario tecnico y el combustible por km no puede superar al transporte por km. */
@Service
public class VehiculoService {

    public static final Set<String> TIPOS = Set.of("EMPRESA", "PARTICULAR");

    private final VehiculoRepository vehiculos;
    private final UsuarioRepository usuarios;

    public VehiculoService(VehiculoRepository vehiculos, UsuarioRepository usuarios) {
        this.vehiculos = vehiculos;
        this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public List<VehiculoDto> listar() {
        return vehiculos.findAllByOrderByIdAsc().stream().map(VehiculoDto::de).toList();
    }

    @Transactional(readOnly = true)
    public VehiculoDto obtener(int id) {
        return vehiculos.findById(id).map(VehiculoDto::de)
                .orElseThrow(() -> new NoEncontradoException("No existe el vehículo " + id));
    }

    /** Busca por patente (sin distinguir mayusculas). Lo usa el microservicio de traslados. */
    @Transactional(readOnly = true)
    public VehiculoDto porPatente(String patente) {
        return vehiculos.findByPatente(patente.trim().toUpperCase())
                .map(VehiculoDto::de)
                .orElseThrow(() -> new NoEncontradoException("No existe un vehículo con la patente " + patente));
    }

    @Transactional
    public Guardado<VehiculoDto> guardar(int idRuta, VehiculoDto d) {
        List<String> faltan = new ArrayList<>();
        if (d.id() == null) faltan.add("id");
        if (d.usuarioId() == null) faltan.add("usuarioId");
        if (d.patente() == null) faltan.add("patente");
        if (d.descripcion() == null) faltan.add("descripcion");
        if (d.tipo() == null) faltan.add("tipo");
        if (d.costoCombustiblePorKmClp() == null) faltan.add("costoCombustiblePorKmClp");
        if (d.costoTransportePorKmClp() == null) faltan.add("costoTransportePorKmClp");
        if (!faltan.isEmpty()) {
            throw new ReglaNegocioException("Faltan campos: " + String.join(", ", faltan));
        }
        if (d.id() != idRuta) {
            throw new ReglaNegocioException("La ruta no coincide con el cuerpo");
        }
        if (!TIPOS.contains(d.tipo())) {
            throw new ReglaNegocioException("Tipo de vehículo no admitido: " + d.tipo());
        }
        double combustible = d.costoCombustiblePorKmClp();
        double transporte = d.costoTransportePorKmClp();
        if (combustible <= 0 || transporte <= 0) {
            throw new ReglaNegocioException("Los costos por km deben ser mayores a 0");
        }
        if (combustible > transporte) {
            throw new ReglaNegocioException(
                    "El costo de combustible por km no puede ser mayor que el costo de transporte por km");
        }
        double extra = d.costoExtraPorKgClp() == null ? 0.0 : d.costoExtraPorKgClp();
        if (extra < 0) {
            throw new ReglaNegocioException("El costo extra por kg no puede ser negativo");
        }
        if (d.ultimoUsuarioId() != null && !usuarios.existsById(d.ultimoUsuarioId())) {
            throw new ReglaNegocioException("El último usuario del vehículo no existe");
        }
        Optional<Usuario> duenio = usuarios.findById(d.usuarioId());
        if (duenio.isEmpty() || !List.of("TECNICO", "CONDUCTOR").contains(duenio.get().getRol())) {
            throw new ReglaNegocioException("El vehículo debe asignarse a un técnico o conductor existente");
        }
        String patente = d.patente().trim().toUpperCase();
        if (vehiculos.existsByPatenteAndIdNot(patente, idRuta)) {
            throw new ReglaNegocioException("Ya existe un vehículo con esta patente");
        }

        Optional<Vehiculo> actual = vehiculos.findById(idRuta);
        Vehiculo v = actual.orElseGet(Vehiculo::new);
        v.setId(idRuta);
        v.setUsuarioId(d.usuarioId());
        v.setPatente(patente);
        v.setDescripcion(d.descripcion());
        v.setTipo(d.tipo());
        v.setCostoCombustiblePorKmClp(combustible);
        v.setCostoTransportePorKmClp(transporte);
        v.setCostoExtraPorKgClp(extra);
        v.setUltimoUsuarioId(d.ultimoUsuarioId());
        v.setActivo(d.activo() == null || d.activo());
        vehiculos.save(v);
        return new Guardado<>(VehiculoDto.de(v), actual.isPresent());
    }

    /** Elimina el vehiculo. Si ya tuvo traslados conviene desactivarlo en vez de borrarlo (campo "activo"). */
    @Transactional
    public void eliminar(int id) {
        if (!vehiculos.existsById(id)) {
            throw new NoEncontradoException("No existe el vehículo " + id);
        }
        vehiculos.deleteById(id);
    }

    public long contar() {
        return vehiculos.count();
    }
}
