package cl.teqruta.usuarios;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class VehiculoApiTest extends ApiTestBase {

    @Test
    void listaLosTresVehiculosDeEjemploConDuenoYCostos() throws Exception {
        get("/api/v1/vehiculos").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].usuarioId").value(4))
                .andExpect(jsonPath("$[0].costoCombustiblePorKmClp").value(90.0))
                .andExpect(jsonPath("$[0].costoTransportePorKmClp").value(150.0));
    }

    @Test
    void losVehiculosDeEjemploTraenExtraPorKgYUltimoUsuario() throws Exception {
        get("/api/v1/vehiculos/1").andExpect(jsonPath("$.costoExtraPorKgClp").value(12.0))
                .andExpect(jsonPath("$.ultimoUsuarioId").value(5));
        get("/api/v1/vehiculos/2").andExpect(jsonPath("$.ultimoUsuarioId").doesNotExist());
    }

    @Test
    void guardaExtraPorKgYUltimoUsuario() throws Exception {
        String json = "{\"id\":9,\"usuarioId\":4,\"patente\":\"NNNN12\",\"descripcion\":\"x\",\"tipo\":\"EMPRESA\","
                + "\"costoCombustiblePorKmClp\":80,\"costoTransportePorKmClp\":120,\"costoExtraPorKgClp\":7.5,\"ultimoUsuarioId\":5}";
        put("/api/v1/vehiculos/9", json).andExpect(status().isCreated());
        get("/api/v1/vehiculos/9").andExpect(jsonPath("$.costoExtraPorKgClp").value(7.5))
                .andExpect(jsonPath("$.ultimoUsuarioId").value(5));
    }

    @Test
    void elExtraPorKgNegativoSeRechaza() throws Exception {
        String json = "{\"id\":9,\"usuarioId\":4,\"patente\":\"NNNN12\",\"descripcion\":\"x\",\"tipo\":\"EMPRESA\","
                + "\"costoCombustiblePorKmClp\":80,\"costoTransportePorKmClp\":120,\"costoExtraPorKgClp\":-1}";
        put("/api/v1/vehiculos/9", json).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensaje", containsString("extra")));
    }

    @Test
    void unUltimoUsuarioInexistenteSeRechaza() throws Exception {
        String json = "{\"id\":9,\"usuarioId\":4,\"patente\":\"NNNN12\",\"descripcion\":\"x\",\"tipo\":\"EMPRESA\","
                + "\"costoCombustiblePorKmClp\":80,\"costoTransportePorKmClp\":120,\"ultimoUsuarioId\":999}";
        put("/api/v1/vehiculos/9", json).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void sinExtraNiUltimoUsuarioSeGuardaConExtraCero() throws Exception {
        put("/api/v1/vehiculos/9", vehiculo(9, 4, "NNNN12", 80, 120)).andExpect(status().isCreated());
        get("/api/v1/vehiculos/9").andExpect(jsonPath("$.costoExtraPorKgClp").value(0.0));
    }

    @Test
    void buscaPorPatenteSinDistinguirMayusculas() throws Exception {
        get("/api/v1/vehiculos/patente/bcdf12").andExpect(status().isOk()).andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void patenteInexistenteEs404() throws Exception {
        get("/api/v1/vehiculos/patente/ZZZZ99").andExpect(status().isNotFound());
    }

    @Test
    void creaUnVehiculoConLaPatenteEnMayusculas() throws Exception {
        put("/api/v1/vehiculos/9", vehiculo(9, 4, "nnnn12", 80, 120)).andExpect(status().isCreated());
        get("/api/v1/vehiculos/9").andExpect(jsonPath("$.patente").value("NNNN12")).andExpect(jsonPath("$.usuarioId").value(4));
    }

    @Test
    void reenviarElMismoVehiculoEsIdempotente() throws Exception {
        put("/api/v1/vehiculos/9", vehiculo(9, 4, "NNNN12", 80, 120)).andExpect(status().isCreated());
        put("/api/v1/vehiculos/9", vehiculo(9, 4, "NNNN12", 80, 130)).andExpect(status().isOk());
        get("/api/v1/vehiculos").andExpect(jsonPath("$", hasSize(4)));
        get("/api/v1/vehiculos/9").andExpect(jsonPath("$.costoTransportePorKmClp").value(130.0));
    }

    @Test
    void combustibleMayorAlTransporteSeRechaza() throws Exception {
        put("/api/v1/vehiculos/9", vehiculo(9, 4, "NNNN12", 130, 120))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.mensaje", containsString("combustible")));
    }

    @Test
    void combustibleIgualAlTransporteSeAcepta() throws Exception {
        put("/api/v1/vehiculos/9", vehiculo(9, 4, "NNNN12", 120, 120)).andExpect(status().isCreated());
    }

    @Test
    void combustibleUnPocoMayorTambienSeRechaza() throws Exception {
        put("/api/v1/vehiculos/9", vehiculo(9, 4, "NNNN12", 120.01, 120)).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void costosCeroONegativosSeRechazan() throws Exception {
        put("/api/v1/vehiculos/9", vehiculo(9, 4, "NNNN12", 0, 120))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.mensaje", containsString("mayores a 0")));
        put("/api/v1/vehiculos/9", vehiculo(9, 4, "NNNN12", -5, -1)).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void elDuenoDebeSerUnTecnicoExistente() throws Exception {
        put("/api/v1/vehiculos/9", vehiculo(9, 99, "NNNN12", 80, 120))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.mensaje", containsString("técnico")));
        put("/api/v1/vehiculos/9", vehiculo(9, 2, "NNNN12", 80, 120)).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void patenteRepetidaEnOtroVehiculoSeRechaza() throws Exception {
        put("/api/v1/vehiculos/12", vehiculo(12, 4, "bcdf12", 80, 120))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.mensaje", containsString("patente")));
    }

    @Test
    void unVehiculoPuedeReenviarSuPropiaPatente() throws Exception {
        put("/api/v1/vehiculos/1", vehiculo(1, 4, "BCDF12", 80, 120)).andExpect(status().isOk());
    }

    @Test
    void sePuedeCambiarDeDueno() throws Exception {
        put("/api/v1/vehiculos/1", vehiculo(1, 5, "BCDF12", 80, 120)).andExpect(status().isOk());
        get("/api/v1/vehiculos/1").andExpect(jsonPath("$.usuarioId").value(5));
    }

    @Test
    void tipoInvalidoSeRechaza() throws Exception {
        put("/api/v1/vehiculos/9", vehiculo(9, 4, "NNNN12", 80, 120).replace("EMPRESA", "BICICLETA"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.mensaje", containsString("Tipo")));
    }

    @Test
    void faltanCamposYRutaDistinta() throws Exception {
        put("/api/v1/vehiculos/9", "{\"id\":9,\"patente\":\"NNNN12\"}")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.mensaje", containsString("usuarioId")));
        put("/api/v1/vehiculos/10", vehiculo(9, 4, "NNNN12", 80, 120))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.mensaje", containsString("ruta")));
    }

    @Test
    void eliminaUnVehiculoYLuegoYaNoExiste() throws Exception {
        delete("/api/v1/vehiculos/3").andExpect(status().isNoContent());
        get("/api/v1/vehiculos/3").andExpect(status().isNotFound());
        get("/api/v1/vehiculos").andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void eliminarUnVehiculoInexistenteEs404() throws Exception {
        delete("/api/v1/vehiculos/999").andExpect(status().isNotFound());
    }

    @Test
    void despuesDeEliminarSeReutilizaLaPatente() throws Exception {
        delete("/api/v1/vehiculos/1").andExpect(status().isNoContent());
        put("/api/v1/vehiculos/20", vehiculo(20, 4, "BCDF12", 80, 120)).andExpect(status().isCreated());
    }

    @Test
    void unVehiculoPuedeAsignarseAUnConductor() throws Exception {
        put("/api/v1/usuarios/30", usuario(30, "c30@x.cl", "CONDUCTOR", "2")).andExpect(status().isCreated());
        String json = "{\"id\":40,\"usuarioId\":30,\"patente\":\"CCCC12\",\"descripcion\":\"Camión\",\"tipo\":\"EMPRESA\","
                + "\"costoCombustiblePorKmClp\":80,\"costoTransportePorKmClp\":120,\"costoExtraPorKgClp\":5}";
        put("/api/v1/vehiculos/40", json).andExpect(status().isCreated());
    }
}
