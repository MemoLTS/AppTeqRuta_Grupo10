package cl.teqruta.traslados;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import cl.teqruta.traslados.modelo.VehiculoRemoto;
import cl.teqruta.traslados.servicio.ServicioNoDisponibleException;
import cl.teqruta.traslados.servicio.VehiculosRemotosRest;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

/** Prueba del cliente hacia el microservicio de usuarios, contra un servidor HTTP falso levantado en la prueba. */
class VehiculosRemotosRestTest {

    private HttpServer servidor;
    private final AtomicReference<String> autorizacion = new AtomicReference<>();

    @BeforeEach
    void levantar() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/api/v1/vehiculos/patente/BCDF12", ex -> {
            autorizacion.set(ex.getRequestHeaders().getFirst("Authorization"));
            byte[] cuerpo = "{\"id\":1,\"usuarioId\":4,\"patente\":\"BCDF12\",\"activo\":true,\"campoExtra\":\"x\"}"
                    .getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(200, cuerpo.length);
            ex.getResponseBody().write(cuerpo);
            ex.close();
        });
        servidor.createContext("/api/v1/vehiculos/patente/ZZZZ99", ex -> {
            byte[] cuerpo = "{\"mensaje\":\"no existe\"}".getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(404, cuerpo.length);
            ex.getResponseBody().write(cuerpo);
            ex.close();
        });
        servidor.start();
    }

    @AfterEach
    void detener() {
        servidor.stop(0);
    }

    private VehiculosRemotosRest cliente(String url, String token) {
        return new VehiculosRemotosRest(RestClient.builder(), url, token);
    }

    private String urlServidor() {
        return "http://127.0.0.1:" + servidor.getAddress().getPort() + "/api/v1";
    }

    @Test
    void devuelveElVehiculoIgnorandoCamposDesconocidos() {
        Optional<VehiculoRemoto> v = cliente(urlServidor(), "").porPatente("BCDF12");
        assertTrue(v.isPresent());
        assertEquals(4, v.get().usuarioId());
    }

    @Test
    void enviaElTokenBearerSiHayUno() {
        cliente(urlServidor(), "secreto").porPatente("BCDF12");
        assertEquals("Bearer secreto", autorizacion.get());
    }

    @Test
    void unaPatenteInexistenteDevuelveVacio() {
        assertTrue(cliente(urlServidor(), "").porPatente("ZZZZ99").isEmpty());
    }

    @Test
    void siElServicioNoRespondeLanzaServicioNoDisponible() {
        assertThrows(ServicioNoDisponibleException.class,
                () -> cliente("http://127.0.0.1:1/api/v1", "").porPatente("BCDF12"));
    }
}
