package cl.teqruta.traslados.modelo;

/** JSON de una ubicacion (formato de docs/API_REST.md). */
public record UbicacionDto(Integer id, String nombre, String ciudad, String direccion, String tipo, Boolean activa) {

    public static UbicacionDto de(Ubicacion u) {
        return new UbicacionDto(u.getId(), u.getNombre(), u.getCiudad(), u.getDireccion(), u.getTipo(), u.isActiva());
    }
}
