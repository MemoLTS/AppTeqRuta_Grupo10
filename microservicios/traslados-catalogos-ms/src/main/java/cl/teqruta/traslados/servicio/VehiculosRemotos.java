package cl.teqruta.traslados.servicio;

import cl.teqruta.traslados.modelo.VehiculoRemoto;
import java.util.Optional;

/**
 * Consulta de vehiculos al microservicio de usuarios y vehiculos. Es una interfaz para poder
 * reemplazarla por un doble (Mockito) en las pruebas, sin levantar el otro servicio.
 */
public interface VehiculosRemotos {

    /** El vehiculo con esa patente, o vacio si no existe. Lanza ServicioNoDisponibleException si el otro servicio no responde. */
    Optional<VehiculoRemoto> porPatente(String patente);
}
