package cl.teqruta.traslados.servicio;

/** Una regla del negocio no se cumple. La API responde 422 con {"mensaje": ...}. */
public class ReglaNegocioException extends RuntimeException {
    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
