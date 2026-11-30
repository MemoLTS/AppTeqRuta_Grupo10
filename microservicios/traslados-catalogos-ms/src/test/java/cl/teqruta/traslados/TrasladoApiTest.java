package cl.teqruta.traslados;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.teqruta.traslados.servicio.ServicioNoDisponibleException;
import org.junit.jupiter.api.Test;

class TrasladoApiTest extends ApiTestBase {

    private static final String RUTA = "/api/v1/tecnicos/4/traslados/";

    @Test
    void crea201YReenviar200SinDuplicar() throws Exception {
        put(RUTA + "1", traslado(4, 1, "BCDF12", "PENDIENTE_VALIDACION")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.idLocal").value(1)).andExpect(jsonPath("$.recibido").value(true));
        put(RUTA + "1", traslado(4, 1, "BCDF12", "PENDIENTE_VALIDACION")).andExpect(status().isOk());
        get("/api/v1/traslados").andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void actualizaElEstadoAlReenviar() throws Exception {
        put(RUTA + "1", traslado(4, 1, "BCDF12", "PENDIENTE_VALIDACION")).andExpect(status().isCreated());
        put(RUTA + "1", traslado(4, 1, "BCDF12", "VALIDADO")).andExpect(status().isOk());
        get("/api/v1/traslados").andExpect(jsonPath("$[0].estado").value("VALIDADO"));
    }

    @Test
    void guardaElCuerpoCompletoConSuCalculo() throws Exception {
        put(RUTA + "1", traslado(4, 1, "BCDF12", "VALIDADO")).andExpect(status().isCreated());
        get("/api/v1/traslados").andExpect(jsonPath("$[0].calculo.costoTotalClp").value(20000))
                .andExpect(jsonPath("$[0].patente").value("BCDF12"));
    }

    @Test
    void elMismoIdLocalDeOtroTecnicoEsOtroTraslado() throws Exception {
        put(RUTA + "1", traslado(4, 1, "BCDF12", "VALIDADO")).andExpect(status().isCreated());
        put("/api/v1/tecnicos/5/traslados/1", traslado(5, 1, "GHJK34", "VALIDADO")).andExpect(status().isCreated());
        get("/api/v1/traslados").andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void listaSoloLosTrasladosDeUnTecnico() throws Exception {
        put(RUTA + "1", traslado(4, 1, "BCDF12", "VALIDADO")).andExpect(status().isCreated());
        put("/api/v1/tecnicos/5/traslados/1", traslado(5, 1, "GHJK34", "VALIDADO")).andExpect(status().isCreated());
        get("/api/v1/tecnicos/5/traslados").andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].tecnicoId").value(5));
    }

    @Test
    void laPatenteNoDistingueMayusculas() throws Exception {
        put(RUTA + "1", traslado(4, 1, "bcdf12", "VALIDADO")).andExpect(status().isCreated());
    }

    @Test
    void patenteInexistenteSeRechaza() throws Exception {
        put(RUTA + "1", traslado(4, 1, "ZZZZ99", "VALIDADO")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensaje", containsString("patente")));
    }

    @Test
    void vehiculoDeOtroUsuarioSeRechaza() throws Exception {
        put("/api/v1/tecnicos/5/traslados/1", traslado(5, 1, "BCDF12", "VALIDADO")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensaje", containsString("otro usuario")));
    }

    @Test
    void estadoEnCursoNoSeAcepta() throws Exception {
        put(RUTA + "1", traslado(4, 1, "BCDF12", "EN_CURSO")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensaje", containsString("Estado")));
    }

    @Test
    void ubicacionInexistenteSeRechaza() throws Exception {
        put(RUTA + "1", traslado(4, 1, "BCDF12", "VALIDADO").replace("\"destinoId\":3", "\"destinoId\":99"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.mensaje", containsString("ubicación")));
    }

    @Test
    void camposFaltantesYRutaDistinta() throws Exception {
        put(RUTA + "1", "{\"idLocal\":1,\"tecnicoId\":4}").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensaje", containsString("patente")));
        put(RUTA + "2", traslado(4, 1, "BCDF12", "VALIDADO")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensaje", containsString("ruta")));
    }

    @Test
    void cuerpoQueNoEsObjetoOJsonEs422Or400() throws Exception {
        put(RUTA + "1", "[1,2,3]").andExpect(status().isUnprocessableEntity());
        put(RUTA + "1", "esto no es json").andExpect(status().isBadRequest());
    }

    @Test
    void siElServicioDeVehiculosNoRespondeLaApiResponde503() throws Exception {
        when(vehiculosRemotos.porPatente("BCDF12")).thenThrow(new ServicioNoDisponibleException("caído"));
        put(RUTA + "1", traslado(4, 1, "BCDF12", "VALIDADO")).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.mensaje").exists());
        get("/api/v1/traslados").andExpect(jsonPath("$", hasSize(0)));
    }
}
