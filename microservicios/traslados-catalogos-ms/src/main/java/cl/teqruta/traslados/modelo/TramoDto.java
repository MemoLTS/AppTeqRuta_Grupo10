package cl.teqruta.traslados.modelo;

/** JSON de un tramo (formato de docs/API_REST.md). */
public record TramoDto(Integer id, Integer origenId, Integer destinoId, Double distanciaKm, Integer peajeClp,
                       Boolean activo) {

    public static TramoDto de(Tramo t) {
        return new TramoDto(t.getId(), t.getOrigenId(), t.getDestinoId(), t.getDistanciaKm(), t.getPeajeClp(),
                t.isActivo());
    }
}
