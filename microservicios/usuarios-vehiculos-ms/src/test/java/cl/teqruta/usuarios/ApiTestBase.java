package cl.teqruta.usuarios;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Base de las pruebas de la API: levanta la aplicacion completa con una base H2 en memoria
 * (src/test/resources/application.properties) y llama a los endpoints con MockMvc.
 * Cada prueba corre en una transaccion que se deshace al terminar, asi no se contaminan entre si.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
abstract class ApiTestBase {

    static final String TOKEN = "secreto";

    @Autowired
    protected MockMvc mvc;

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

    /** JSON de un tecnico valido; cada prueba cambia solo lo que necesita. */
    protected static String usuario(int id, String correo, String rol, String jefeId) {
        return """
                {"id":%d,"nombre":"Usuario %d","correo":"%s","rol":"%s","activo":true,
                 "salt":"S","hashClave":"H","jefeId":%s}
                """.formatted(id, id, correo, rol, jefeId);
    }

    protected static String vehiculo(int id, int usuarioId, String patente, double combustible, double transporte) {
        return """
                {"id":%d,"usuarioId":%d,"patente":"%s","descripcion":"Vehiculo de prueba","tipo":"EMPRESA",
                 "costoCombustiblePorKmClp":%s,"costoTransportePorKmClp":%s,"activo":true}
                """.formatted(id, usuarioId, patente, combustible, transporte);
    }
}
