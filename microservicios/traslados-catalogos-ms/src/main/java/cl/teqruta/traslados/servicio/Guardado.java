package cl.teqruta.traslados.servicio;

/** Resultado de un PUT idempotente: se creo (201) o ya existia (200). */
public record Guardado<T>(T valor, boolean creado) {
}
