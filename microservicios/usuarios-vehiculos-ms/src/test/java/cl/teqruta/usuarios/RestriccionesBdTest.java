package cl.teqruta.usuarios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import cl.teqruta.usuarios.modelo.Vehiculo;
import cl.teqruta.usuarios.repositorio.UsuarioRepository;
import cl.teqruta.usuarios.repositorio.VehiculoRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * La propia base de datos hace cumplir las reglas aunque se salte la validacion del servicio.
 * Extiende ApiTestBase para compartir el mismo contexto de Spring (y la misma base H2) que las demas pruebas.
 */
class RestriccionesBdTest extends ApiTestBase {

    @Autowired VehiculoRepository vehiculos;
    @Autowired UsuarioRepository usuarios;
    @Autowired EntityManager em;

    private Vehiculo vehiculo(int id, String patente, double combustible, double transporte) {
        Vehiculo v = new Vehiculo();
        v.setId(id);
        v.setUsuarioId(4);
        v.setPatente(patente);
        v.setDescripcion("d");
        v.setTipo("EMPRESA");
        v.setCostoCombustiblePorKmClp(combustible);
        v.setCostoTransportePorKmClp(transporte);
        return v;
    }

    @Test
    void checkCombustibleNoPuedeSuperarAlTransporte() {
        assertThrows(DataIntegrityViolationException.class, () -> vehiculos.saveAndFlush(vehiculo(50, "ZZZZ99", 200, 100)));
    }

    @Test
    void combustibleIgualAlTransporteEsValido() {
        vehiculos.saveAndFlush(vehiculo(50, "ZZZZ99", 100, 100));
        assertEquals(4, vehiculos.count());
    }

    @Test
    void patenteUnica() {
        assertThrows(DataIntegrityViolationException.class, () -> vehiculos.saveAndFlush(vehiculo(50, "BCDF12", 50, 100)));
    }

    @Test
    void sembradoDeEjemploCompleto() {
        assertEquals(7, usuarios.count());
        assertEquals(3, vehiculos.count());
    }
}
