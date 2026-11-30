package cl.teqruta.usuarios.servicio;

/** Resultado de un PUT idempotente: el valor guardado y si se creo (201) o ya existia (200). */
public record Guardado<T>(T valor, boolean creado) {
}
