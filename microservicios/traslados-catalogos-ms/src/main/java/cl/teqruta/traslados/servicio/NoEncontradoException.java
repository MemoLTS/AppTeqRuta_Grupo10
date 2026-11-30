package cl.teqruta.traslados.servicio;

/** El registro pedido no existe. La API responde 404. */
public class NoEncontradoException extends RuntimeException {
    public NoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
