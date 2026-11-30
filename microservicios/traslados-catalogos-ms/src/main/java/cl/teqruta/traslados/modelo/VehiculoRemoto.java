package cl.teqruta.traslados.modelo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Lo que este microservicio necesita saber de un vehiculo, que vive en el microservicio de usuarios. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record VehiculoRemoto(Integer id, Integer usuarioId, String patente, Boolean activo) {
}
