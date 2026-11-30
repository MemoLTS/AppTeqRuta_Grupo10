package cl.teqruta.traslados.servicio;

import cl.teqruta.traslados.modelo.Traslado;
import cl.teqruta.traslados.modelo.TrasladoId;
import cl.teqruta.traslados.modelo.VehiculoRemoto;
import cl.teqruta.traslados.repositorio.TrasladoRepository;
import cl.teqruta.traslados.repositorio.UbicacionRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Traslados que envia la app. La llave es (tecnicoId, idLocal): enviar dos veces lo mismo deja un solo registro.
 * Valida contra el microservicio de usuarios y vehiculos que la patente exista y pertenezca al tecnico.
 */
@Service
public class TrasladoService {

    public static final Set<String> ESTADOS = Set.of("PENDIENTE_VALIDACION", "VALIDADO", "RECHAZADO");
    private static final List<String> OBLIGATORIOS =
            List.of("idLocal", "tecnicoId", "patente", "origenId", "destinoId", "inicioMs", "estado");

    private final TrasladoRepository traslados;
    private final UbicacionRepository ubicaciones;
    private final VehiculosRemotos vehiculos;
    private final ObjectMapper json;
    private final java.util.function.LongSupplier reloj;

    public TrasladoService(TrasladoRepository traslados, UbicacionRepository ubicaciones,
                           VehiculosRemotos vehiculos, ObjectMapper json) {
        this.traslados = traslados;
        this.ubicaciones = ubicaciones;
        this.vehiculos = vehiculos;
        this.json = json;
        this.reloj = System::currentTimeMillis;
    }

    @Transactional(readOnly = true)
    public List<JsonNode> listar() {
        return traslados.findAllByOrderByTecnicoIdAscIdLocalAsc().stream().map(this::leer).toList();
    }

    @Transactional(readOnly = true)
    public List<JsonNode> listarDe(int tecnicoId) {
        return traslados.findAllByOrderByTecnicoIdAscIdLocalAsc().stream()
                .filter(t -> t.getTecnicoId() == tecnicoId).map(this::leer).toList();
    }

    @Transactional
    public Guardado<JsonNode> guardar(int tecnicoId, int idLocal, JsonNode cuerpo) {
        List<String> faltan = new ArrayList<>();
        for (String campo : OBLIGATORIOS) {
            if (!cuerpo.hasNonNull(campo)) faltan.add(campo);
        }
        if (!faltan.isEmpty()) {
            throw new ReglaNegocioException("Faltan campos: " + String.join(", ", faltan));
        }
        if (cuerpo.get("tecnicoId").asInt() != tecnicoId || cuerpo.get("idLocal").asInt() != idLocal) {
            throw new ReglaNegocioException("La ruta no coincide con el cuerpo");
        }
        String estado = cuerpo.get("estado").asText();
        if (!ESTADOS.contains(estado)) {
            throw new ReglaNegocioException("Estado no admitido: " + estado);
        }
        String patente = cuerpo.get("patente").asText().trim().toUpperCase();
        VehiculoRemoto vehiculo = vehiculos.porPatente(patente)
                .orElseThrow(() -> new ReglaNegocioException("La patente no existe: " + patente));
        // El vehiculo pertenece a un usuario: solo su dueno registra traslados con el
        if (vehiculo.usuarioId() == null || vehiculo.usuarioId() != tecnicoId) {
            throw new ReglaNegocioException("El vehículo " + patente + " pertenece a otro usuario");
        }
        int origenId = cuerpo.get("origenId").asInt();
        int destinoId = cuerpo.get("destinoId").asInt();
        if (!ubicaciones.existsById(origenId)) {
            throw new ReglaNegocioException("La ubicación no existe: origenId = " + origenId);
        }
        if (!ubicaciones.existsById(destinoId)) {
            throw new ReglaNegocioException("La ubicación no existe: destinoId = " + destinoId);
        }

        Optional<Traslado> actual = traslados.findById(new TrasladoId(tecnicoId, idLocal));
        Traslado t = actual.orElseGet(Traslado::new);
        t.setTecnicoId(tecnicoId);
        t.setIdLocal(idLocal);
        t.setPatente(patente);
        t.setOrigenId(origenId);
        t.setDestinoId(destinoId);
        t.setEstado(estado);
        t.setCuerpo(cuerpo.toString());
        t.setActualizadoMs(reloj.getAsLong());
        traslados.save(t);
        return new Guardado<>(cuerpo, actual.isPresent());
    }

    private JsonNode leer(Traslado t) {
        try {
            return json.readTree(t.getCuerpo());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("El traslado " + t.getIdLocal() + " guardado no es un JSON válido", e);
        }
    }

    public long contar() {
        return traslados.count();
    }
}
