package cl.teqruta.usuarios;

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
                .andExpect(jsonPath("$.baseDatos").value("h2"))
                .andExpect(jsonPath("$.registros.usuarios").value(7))
                .andExpect(jsonPath("$.registros.vehiculos").value(3));
    }

    @Test
    void sinTokenEs401() throws Exception {
        mvc.perform(get("/api/v1/vehiculos")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").exists());
    }

    @Test
    void conTokenMaloEs401() throws Exception {
        mvc.perform(get("/api/v1/usuarios").header("Authorization", "Bearer malo")).andExpect(status().isUnauthorized());
    }

    @Test
    void unPutSinTokenNoGuardaNada() throws Exception {
        mvc.perform(put("/api/v1/usuarios/50").contentType(MediaType.APPLICATION_JSON)
                .content(usuario(50, "x@x.cl", "TECNICO", "2"))).andExpect(status().isUnauthorized());
        get("/api/v1/usuarios/50").andExpect(status().isNotFound());
    }

    @Test
    void rutaDesconocidaEs404() throws Exception {
        get("/api/v1/nada").andExpect(status().isNotFound());
    }
}
