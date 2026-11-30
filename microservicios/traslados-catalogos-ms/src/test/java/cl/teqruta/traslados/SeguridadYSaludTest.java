package cl.teqruta.traslados;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class SeguridadYSaludTest extends ApiTestBase {

    @Test
    void saludNoPideTokenYMuestraLosRegistros() throws Exception {
        mvc.perform(get("/api/v1/salud")).andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.registros.ubicaciones").value(5))
                .andExpect(jsonPath("$.registros.tramos").value(6))
                .andExpect(jsonPath("$.registros.traslados").value(0));
    }

    @Test
    void sinTokenOConTokenMaloEs401() throws Exception {
        mvc.perform(get("/api/v1/tramos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/tramos").header("Authorization", "Bearer malo")).andExpect(status().isUnauthorized());
    }

    @Test
    void unPutSinTokenNoGuardaNada() throws Exception {
        mvc.perform(put("/api/v1/tecnicos/4/traslados/1").contentType(MediaType.APPLICATION_JSON)
                .content(traslado(4, 1, "BCDF12", "VALIDADO"))).andExpect(status().isUnauthorized());
        get("/api/v1/traslados").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void rutaDesconocidaEs404() throws Exception {
        get("/api/v1/nada").andExpect(status().isNotFound());
    }
}
