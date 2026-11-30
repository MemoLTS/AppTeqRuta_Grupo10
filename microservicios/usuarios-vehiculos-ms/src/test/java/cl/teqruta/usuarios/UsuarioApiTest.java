package cl.teqruta.usuarios;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class UsuarioApiTest extends ApiTestBase {

    @Test
    void listaLosSieteUsuariosDeEjemplo() throws Exception {
        get("/api/v1/usuarios").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(7)))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[3].rol").value("TECNICO"))
                .andExpect(jsonPath("$[3].jefeId").value(2));
    }

    @Test
    void obtienePorId() throws Exception {
        get("/api/v1/usuarios/4").andExpect(status().isOk()).andExpect(jsonPath("$.correo").value("tecnico1@teqruta.cl"));
    }

    @Test
    void usuarioInexistenteEs404() throws Exception {
        get("/api/v1/usuarios/999").andExpect(status().isNotFound()).andExpect(jsonPath("$.mensaje").exists());
    }

    @Test
    void creaUnUsuarioNuevoConCreated() throws Exception {
        put("/api/v1/usuarios/8", usuario(8, "t8@x.cl", "TECNICO", "2"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(8)).andExpect(jsonPath("$.recibido").value(true));
        get("/api/v1/usuarios").andExpect(jsonPath("$", hasSize(8)));
    }

    @Test
    void reenviarElMismoUsuarioEsIdempotente() throws Exception {
        put("/api/v1/usuarios/8", usuario(8, "t8@x.cl", "TECNICO", "2")).andExpect(status().isCreated());
        put("/api/v1/usuarios/8", usuario(8, "t8@x.cl", "TECNICO", "2")).andExpect(status().isOk());
        get("/api/v1/usuarios").andExpect(jsonPath("$", hasSize(8)));
    }

    @Test
    void actualizaLosDatosDeUnUsuario() throws Exception {
        put("/api/v1/usuarios/8", usuario(8, "t8@x.cl", "TECNICO", "2")).andExpect(status().isCreated());
        put("/api/v1/usuarios/8", usuario(8, "nuevo8@x.cl", "TECNICO", "3")).andExpect(status().isOk());
        get("/api/v1/usuarios/8").andExpect(jsonPath("$.correo").value("nuevo8@x.cl")).andExpect(jsonPath("$.jefeId").value(3));
    }

    @Test
    void desactivarUnUsuarioLoDejaGuardadoComoInactivo() throws Exception {
        String inactivo = usuario(8, "t8@x.cl", "TECNICO", "2").replace("\"activo\":true", "\"activo\":false");
        put("/api/v1/usuarios/8", usuario(8, "t8@x.cl", "TECNICO", "2")).andExpect(status().isCreated());
        put("/api/v1/usuarios/8", inactivo).andExpect(status().isOk());
        get("/api/v1/usuarios/8").andExpect(jsonPath("$.activo").value(false));
    }

    @Test
    void sinClaveConservaLaAnterior() throws Exception {
        put("/api/v1/usuarios/8", usuario(8, "t8@x.cl", "TECNICO", "2")).andExpect(status().isCreated());
        String sinClave = usuario(8, "t8@x.cl", "TECNICO", "2").replace("\"salt\":\"S\"", "\"salt\":\"\"").replace("\"hashClave\":\"H\"", "\"hashClave\":\"\"");
        put("/api/v1/usuarios/8", sinClave).andExpect(status().isOk());
        get("/api/v1/usuarios/8").andExpect(jsonPath("$.salt").value("S")).andExpect(jsonPath("$.hashClave").value("H"));
    }

    @Test
    void unaClaveNuevaReemplazaALaAnterior() throws Exception {
        put("/api/v1/usuarios/8", usuario(8, "t8@x.cl", "TECNICO", "2")).andExpect(status().isCreated());
        put("/api/v1/usuarios/8", usuario(8, "t8@x.cl", "TECNICO", "2").replace("\"salt\":\"S\"", "\"salt\":\"S2\"")).andExpect(status().isOk());
        get("/api/v1/usuarios/8").andExpect(jsonPath("$.salt").value("S2"));
    }

    @Test
    void correoRepetidoSeRechazaSinDistinguirMayusculas() throws Exception {
        put("/api/v1/usuarios/9", usuario(9, "TECNICO1@teqruta.cl", "TECNICO", "2"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.mensaje", containsString("correo")));
    }

    @Test
    void elMismoUsuarioPuedeReenviarSuCorreo() throws Exception {
        put("/api/v1/usuarios/4", usuario(4, "tecnico1@teqruta.cl", "TECNICO", "2")).andExpect(status().isOk());
    }

    @Test
    void soloUnTecnicoPuedeTenerJefe() throws Exception {
        put("/api/v1/usuarios/8", usuario(8, "g8@x.cl", "GERENCIA_FINANZAS", "2"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.mensaje", containsString("técnico")));
    }

    @Test
    void elJefeDebeExistirYSerJefeDeServicio() throws Exception {
        put("/api/v1/usuarios/8", usuario(8, "t8@x.cl", "TECNICO", "99")).andExpect(status().isUnprocessableEntity());
        put("/api/v1/usuarios/8", usuario(8, "t8@x.cl", "TECNICO", "7")).andExpect(status().isUnprocessableEntity());
        put("/api/v1/usuarios/8", usuario(8, "t8@x.cl", "TECNICO", "5")).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void unTecnicoPuedeNoTenerJefe() throws Exception {
        put("/api/v1/usuarios/8", usuario(8, "t8@x.cl", "TECNICO", "null")).andExpect(status().isCreated());
    }

    @Test
    void rolInvalidoSeRechaza() throws Exception {
        put("/api/v1/usuarios/8", usuario(8, "t8@x.cl", "SUPERUSUARIO", "null"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.mensaje", containsString("Rol")));
    }

    @Test
    void nombreVacioOCorreoSinArrobaSeRechazan() throws Exception {
        put("/api/v1/usuarios/8", usuario(8, "sin-arroba", "TECNICO", "2")).andExpect(status().isUnprocessableEntity());
        put("/api/v1/usuarios/8", usuario(8, "t8@x.cl", "TECNICO", "2").replace("Usuario 8", "   ")).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void faltanCamposSeIndicanEnElMensaje() throws Exception {
        put("/api/v1/usuarios/8", "{\"id\":8,\"nombre\":\"X\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensaje", containsString("correo")))
                .andExpect(jsonPath("$.mensaje", containsString("rol")));
    }

    @Test
    void laRutaDebeCoincidirConElCuerpo() throws Exception {
        put("/api/v1/usuarios/8", usuario(11, "t11@x.cl", "TECNICO", "2"))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.mensaje", containsString("ruta")));
    }

    @Test
    void unEnvioInvalidoNoDejaNadaGuardado() throws Exception {
        put("/api/v1/usuarios/8", usuario(8, "t8@x.cl", "SUPERUSUARIO", "null")).andExpect(status().isUnprocessableEntity());
        get("/api/v1/usuarios/8").andExpect(status().isNotFound());
    }

    @Test
    void cuerpoQueNoEsJsonEs400() throws Exception {
        put("/api/v1/usuarios/8", "esto no es json").andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensaje").exists());
    }

    @Test
    void unConductorPuedeTenerJefeDeServicio() throws Exception {
        put("/api/v1/usuarios/30", usuario(30, "c30@x.cl", "CONDUCTOR", "2")).andExpect(status().isCreated());
    }

    @Test
    void ungerenteNoPuedeTenerJefe() throws Exception {
        put("/api/v1/usuarios/31", usuario(31, "g31@x.cl", "GERENCIA_FINANZAS", "2")).andExpect(status().isUnprocessableEntity());
    }
}
