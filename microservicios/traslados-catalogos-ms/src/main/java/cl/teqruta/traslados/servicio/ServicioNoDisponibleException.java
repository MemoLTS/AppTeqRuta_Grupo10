package cl.teqruta.traslados.servicio;

/** Otro microservicio no responde. La API responde 503. */
public class ServicioNoDisponibleException extends RuntimeException {
    public ServicioNoDisponibleException(String mensaje) {
        super(mensaje);
    }
}
