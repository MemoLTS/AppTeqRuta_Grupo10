package cl.teqruta.traslados.config;

import cl.teqruta.traslados.modelo.Tramo;
import cl.teqruta.traslados.modelo.Ubicacion;
import cl.teqruta.traslados.repositorio.TramoRepository;
import cl.teqruta.traslados.repositorio.UbicacionRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Carga las ubicaciones y tramos de ejemplo (los mismos ids de la app) solo si las tablas estan vacias. */
@Component
@ConditionalOnProperty(name = "teqruta.seed", havingValue = "true", matchIfMissing = true)
public class CargaInicial implements ApplicationRunner {

    private final UbicacionRepository ubicaciones;
    private final TramoRepository tramos;

    public CargaInicial(UbicacionRepository ubicaciones, TramoRepository tramos) {
        this.ubicaciones = ubicaciones;
        this.tramos = tramos;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (ubicaciones.count() > 0) {
            return;
        }
        ubicacion(1, "Centro de Distribución Concepción", "Concepción", "Dirección de la sede", "SEDE");
        ubicacion(2, "Bodega Cliente Concepción", "Concepción", "Dirección de ejemplo 100", "CLIENTE");
        ubicacion(3, "Centro de Acopio Chillán", "Chillán", "Dirección de ejemplo 200", "CLIENTE");
        ubicacion(4, "Terminal Cliente Los Ángeles", "Los Ángeles", "Dirección de ejemplo 300", "CLIENTE");
        ubicacion(5, "Bodega Cliente Temuco", "Temuco", "Dirección de ejemplo 400", "CLIENTE");

        tramo(1, 1, 2, 8.0, 0);
        tramo(2, 1, 3, 112.0, 3200);
        tramo(3, 1, 4, 110.0, 3000);
        tramo(4, 1, 5, 285.0, 9000);
        tramo(5, 2, 3, 118.0, 3200);
        tramo(6, 3, 4, 100.0, 2500);
    }

    private void ubicacion(int id, String nombre, String ciudad, String direccion, String tipo) {
        Ubicacion u = new Ubicacion();
        u.setId(id);
        u.setNombre(nombre);
        u.setCiudad(ciudad);
        u.setDireccion(direccion);
        u.setTipo(tipo);
        ubicaciones.save(u);
    }

    private void tramo(int id, int origen, int destino, double km, int peaje) {
        Tramo t = new Tramo();
        t.setId(id);
        t.setOrigenId(origen);
        t.setDestinoId(destino);
        t.setDistanciaKm(km);
        t.setPeajeClp(peaje);
        tramos.save(t);
    }
}
