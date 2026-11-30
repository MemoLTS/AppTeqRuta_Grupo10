package cl.teqruta.usuarios.modelo;

/** JSON de un vehiculo (mismo formato que docs/API_REST.md). Los dos ultimos campos nuevos son opcionales. */
public record VehiculoDto(Integer id, Integer usuarioId, String patente, String descripcion, String tipo,
                          Double costoCombustiblePorKmClp, Double costoTransportePorKmClp, Boolean activo,
                          Double costoExtraPorKgClp, Integer ultimoUsuarioId) {

    /** Constructor sin los campos opcionales (extra por kg = 0 y sin ultimo usuario). */
    public VehiculoDto(Integer id, Integer usuarioId, String patente, String descripcion, String tipo,
                       Double costoCombustiblePorKmClp, Double costoTransportePorKmClp, Boolean activo) {
        this(id, usuarioId, patente, descripcion, tipo, costoCombustiblePorKmClp, costoTransportePorKmClp, activo,
                null, null);
    }

    public static VehiculoDto de(Vehiculo v) {
        return new VehiculoDto(v.getId(), v.getUsuarioId(), v.getPatente(), v.getDescripcion(), v.getTipo(),
                v.getCostoCombustiblePorKmClp(), v.getCostoTransportePorKmClp(), v.isActivo(),
                v.getCostoExtraPorKgClp(), v.getUltimoUsuarioId());
    }
}
