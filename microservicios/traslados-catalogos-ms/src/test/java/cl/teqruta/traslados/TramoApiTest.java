package cl.teqruta.traslados;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class TramoApiTest extends ApiTestBase {

    @Test
    void listaLosSeisTramosDeEjemplo() throws Exception {
        get("/api/v1/tramos").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[1].distanciaKm").value(112.0)).andExpect(jsonPath("$[1].peajeClp").value(3200));
    }

    @Test
    void obtienePorIdOResponde404() throws Exception {
        get("/api/v1/tramos/2").andExpect(status().isOk()).andExpect(jsonPath("$.origenId").value(1));
        get("/api/v1/tramos/99").andExpect(status().isNotFound());
    }

    @Test
    void creaUnTramoConDecimalesYLuegoLoActualiza() throws Exception {
        put("/api/v1/tramos/7", tramo(7, 2, 4, "95.5", "1500")).andExpect(status().isCreated());
        put("/api/v1/tramos/7", tramo(7, 2, 4, "96", "1600")).andExpect(status().isOk());
        get("/api/v1/tramos/7").andExpect(jsonPath("$.distanciaKm").value(96.0)).andExpect(jsonPath("$.peajeClp").value(1600));
        get("/api/v1/tramos").andExpect(jsonPath("$", hasSize(7)));
    }

    @Test
    void sinPeajeSeAsumeCero() throws Exception {
        put("/api/v1/tramos/7", "{\"id\":7,\"origenId\":2,\"destinoId\":4,\"distanciaKm\":50}").andExpect(status().isCreated());
        get("/api/v1/tramos/7").andExpect(jsonPath("$.peajeClp").value(0));
    }

    @Test
    void origenIgualAlDestinoSeRechaza() throws Exception {
        put("/api/v1/tramos/7", tramo(7, 2, 2, "10", "0")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensaje", containsString("distinto")));
    }

    @Test
    void lasUbicacionesDebenExistir() throws Exception {
        put("/api/v1/tramos/7", tramo(7, 2, 99, "10", "0")).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void yaExisteUnTramoEntreEsasUbicacionesEnCualquierSentido() throws Exception {
        put("/api/v1/tramos/7", tramo(7, 3, 1, "10", "0")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensaje", containsString("Ya existe")));
    }

    @Test
    void distanciaYPeajeFueraDeRangoSeRechazan() throws Exception {
        put("/api/v1/tramos/7", tramo(7, 2, 4, "0", "0")).andExpect(status().isUnprocessableEntity());
        put("/api/v1/tramos/7", tramo(7, 2, 4, "1501", "0")).andExpect(status().isUnprocessableEntity());
        put("/api/v1/tramos/7", tramo(7, 2, 4, "10", "-1")).andExpect(status().isUnprocessableEntity());
        put("/api/v1/tramos/7", tramo(7, 2, 4, "10", "200001")).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void peajeCeroEsValido() throws Exception {
        put("/api/v1/tramos/7", tramo(7, 2, 4, "10", "0")).andExpect(status().isCreated());
    }

    @Test
    void camposFaltantesYRutaDistinta() throws Exception {
        put("/api/v1/tramos/7", "{\"id\":7}").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensaje", containsString("origenId")));
        put("/api/v1/tramos/8", tramo(7, 2, 4, "10", "0")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensaje", containsString("ruta")));
    }

    @Test
    void eliminaUnTramo() throws Exception {
        delete("/api/v1/tramos/6").andExpect(status().isNoContent());
        get("/api/v1/tramos/6").andExpect(status().isNotFound());
        get("/api/v1/tramos").andExpect(jsonPath("$", hasSize(5)));
    }

    @Test
    void eliminarUnTramoInexistenteEs404() throws Exception {
        delete("/api/v1/tramos/99").andExpect(status().isNotFound());
    }
}
