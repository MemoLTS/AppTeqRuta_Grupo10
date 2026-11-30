package cl.teqruta.traslados;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class UbicacionApiTest extends ApiTestBase {

    @Test
    void listaLasCincoUbicacionesDeEjemplo() throws Exception {
        get("/api/v1/ubicaciones").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].tipo").value("SEDE")).andExpect(jsonPath("$[2].ciudad").value("Chillán"));
    }

    @Test
    void obtienePorIdOResponde404() throws Exception {
        get("/api/v1/ubicaciones/3").andExpect(status().isOk()).andExpect(jsonPath("$.id").value(3));
        get("/api/v1/ubicaciones/99").andExpect(status().isNotFound());
    }

    @Test
    void creaYLuegoActualizaUnaUbicacion() throws Exception {
        put("/api/v1/ubicaciones/6", ubicacion(6, "Bodega Nueva", "Osorno", "Calle 123", "CLIENTE")).andExpect(status().isCreated());
        put("/api/v1/ubicaciones/6", ubicacion(6, "Bodega Nueva", "Puerto Montt", "Calle 123", "CLIENTE")).andExpect(status().isOk());
        get("/api/v1/ubicaciones/6").andExpect(jsonPath("$.ciudad").value("Puerto Montt"));
        get("/api/v1/ubicaciones").andExpect(jsonPath("$", hasSize(6)));
    }

    @Test
    void nombreRepetidoSeRechazaSinDistinguirMayusculas() throws Exception {
        put("/api/v1/ubicaciones/6", ubicacion(6, "CENTRO DE DISTRIBUCIÓN CONCEPCIÓN", "Osorno", "Calle 123", "CLIENTE"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.mensaje", containsString("nombre")));
    }

    @Test
    void textosMuyCortosSeRechazan() throws Exception {
        put("/api/v1/ubicaciones/6", ubicacion(6, "ab", "Osorno", "Calle 123", "CLIENTE")).andExpect(status().isUnprocessableEntity());
        put("/api/v1/ubicaciones/6", ubicacion(6, "Bodega Nueva", "Osorno", "x", "CLIENTE")).andExpect(status().isUnprocessableEntity());
        put("/api/v1/ubicaciones/6", ubicacion(6, "Bodega Nueva", "  ", "Calle 123", "CLIENTE")).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void tipoInvalidoYCamposFaltantes() throws Exception {
        put("/api/v1/ubicaciones/6", ubicacion(6, "Bodega Nueva", "Osorno", "Calle 123", "OTRO")).andExpect(status().isUnprocessableEntity());
        put("/api/v1/ubicaciones/6", "{\"id\":6,\"nombre\":\"Algo\"}")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.mensaje", containsString("ciudad")));
        put("/api/v1/ubicaciones/7", ubicacion(6, "Bodega Nueva", "Osorno", "Calle 123", "CLIENTE"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.mensaje", containsString("ruta")));
    }

    @Test
    void sePuedeDesactivarUnaUbicacion() throws Exception {
        put("/api/v1/ubicaciones/5", ubicacion(5, "Bodega Cliente Temuco", "Temuco", "Dirección de ejemplo 400", "CLIENTE")
                .replace("\"activa\":true", "\"activa\":false")).andExpect(status().isOk());
        get("/api/v1/ubicaciones/5").andExpect(jsonPath("$.activa").value(false));
    }

    @Test
    void eliminaUnaUbicacionSinUso() throws Exception {
        put("/api/v1/ubicaciones/6", ubicacion(6, "Bodega Nueva", "Osorno", "Calle 123", "CLIENTE")).andExpect(status().isCreated());
        delete("/api/v1/ubicaciones/6").andExpect(status().isNoContent());
        get("/api/v1/ubicaciones/6").andExpect(status().isNotFound());
    }

    @Test
    void noElimina_unaUbicacionUsadaPorUnTramo() throws Exception {
        delete("/api/v1/ubicaciones/3").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensaje", containsString("en uso")));
        get("/api/v1/ubicaciones/3").andExpect(status().isOk());
    }

    @Test
    void eliminarUnaUbicacionInexistenteEs404() throws Exception {
        delete("/api/v1/ubicaciones/99").andExpect(status().isNotFound());
    }
}
