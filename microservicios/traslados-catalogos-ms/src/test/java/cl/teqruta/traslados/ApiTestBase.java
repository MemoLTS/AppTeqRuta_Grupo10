package cl.teqruta.traslados;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import cl.teqruta.traslados.modelo.VehiculoRemoto;
import cl.teqruta.traslados.servicio.VehiculosRemotos;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Base de las pruebas: aplicacion completa con H2 en memoria y MockMvc. El microservicio de usuarios y
 * vehiculos se reemplaza por un doble de Mockito (los vehiculos BCDF12 -> tecnico 4 y GHJK34 -> tecnico 5).
 * Todas las pruebas comparten este contexto para no pisarse la misma base en memoria.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
abstract class ApiTestBase {

    static final String TOKEN = "secreto";

    @Autowired
    protected MockMvc mvc;

    @MockBean
    protected VehiculosRemotos vehiculosRemotos;

    @BeforeEach
    void vehiculosDeEjemplo() {
        when(vehiculosRemotos.porPatente("BCDF12")).thenReturn(Optional.of(new VehiculoRemoto(1, 4, "BCDF12", true)));
        when(vehiculosRemotos.porPatente("GHJK34")).thenReturn(Optional.of(new VehiculoRemoto(2, 5, "GHJK34", true)));
        when(vehiculosRemotos.porPatente("ZZZZ99")).thenReturn(Optional.empty());
    }

    protected ResultActions get(String ruta) throws Exception {
        return mvc.perform(get(ruta).header("Authorization", "Bearer " + TOKEN));
    }

    protected ResultActions put(String ruta, String json) throws Exception {
        return mvc.perform(put(ruta).header("Authorization", "Bearer " + TOKEN)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    protected ResultActions delete(String ruta) throws Exception {
        return mvc.perform(delete(ruta).header("Authorization", "Bearer " + TOKEN));
    }

    protected static String ubicacion(int id, String nombre, String ciudad, String direccion, String tipo) {
        return """
                {"id":%d,"nombre":"%s","ciudad":"%s","direccion":"%s","tipo":"%s","activa":true}
                """.formatted(id, nombre, ciudad, direccion, tipo);
    }

    protected static String tramo(int id, int origen, int destino, String km, String peaje) {
        return """
                {"id":%d,"origenId":%d,"destinoId":%d,"distanciaKm":%s,"peajeClp":%s,"activo":true}
                """.formatted(id, origen, destino, km, peaje);
    }

    protected static String traslado(int tecnicoId, int idLocal, String patente, String estado) {
        return """
                {"idLocal":%d,"tecnicoId":%d,"patente":"%s","origenId":1,"destinoId":3,"inicioMs":1000,
                 "estado":"%s","calculo":{"costoTotalClp":20000,"hayDesviacion":false}}
                """.formatted(idLocal, tecnicoId, patente, estado);
    }
}
