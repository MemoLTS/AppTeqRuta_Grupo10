package cl.teqruta.traslados.servicio;

import cl.teqruta.traslados.modelo.VehiculoRemoto;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Implementacion real: GET {usuarios-url}/vehiculos/patente/{patente} al microservicio de usuarios. */
@Component
public class VehiculosRemotosRest implements VehiculosRemotos {

    private final RestClient cliente;

    public VehiculosRemotosRest(RestClient.Builder builder,
                                @Value("${teqruta.usuarios-url}") String urlBase,
                                @Value("${teqruta.token:}") String token) {
        RestClient.Builder b = builder.baseUrl(urlBase);
        if (!token.isBlank()) {
            b = b.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        this.cliente = b.build();
    }

    @Override
    public Optional<VehiculoRemoto> porPatente(String patente) {
        try {
            VehiculoRemoto v = cliente.get().uri("/vehiculos/patente/{patente}", patente)
                    .retrieve().body(VehiculoRemoto.class);
            return Optional.ofNullable(v);
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException e) {
            throw new ServicioNoDisponibleException("No se pudo consultar el servicio de usuarios y vehículos");
        }
    }
}
