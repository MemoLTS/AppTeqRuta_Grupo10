package cl.teqruta.usuarios.config;

import cl.teqruta.usuarios.modelo.Usuario;
import cl.teqruta.usuarios.modelo.Vehiculo;
import cl.teqruta.usuarios.repositorio.UsuarioRepository;
import cl.teqruta.usuarios.repositorio.VehiculoRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Carga los usuarios y vehiculos de ejemplo (los mismos ids de la app) solo si las tablas estan vacias. */
@Component
@ConditionalOnProperty(name = "teqruta.seed", havingValue = "true", matchIfMissing = true)
public class CargaInicial implements ApplicationRunner {

    private final UsuarioRepository usuarios;
    private final VehiculoRepository vehiculos;

    public CargaInicial(UsuarioRepository usuarios, VehiculoRepository vehiculos) {
        this.usuarios = usuarios;
        this.vehiculos = vehiculos;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (usuarios.count() > 0) {
            return;  // ya hay datos: nunca se pisan al reiniciar
        }
        // Primero los jefes, porque los tecnicos hacen referencia a ellos
        usuario(1, "Administrador TeqRuta", "admin@teqruta.cl", "ADMINISTRADOR", null);
        usuario(2, "Jefa Servicio Uno", "jefe1@teqruta.cl", "JEFE_SERVICIO", null);
        usuario(3, "Jefe Servicio Dos", "jefe2@teqruta.cl", "JEFE_SERVICIO", null);
        usuario(7, "Gerencia Finanzas", "gerencia@teqruta.cl", "GERENCIA_FINANZAS", null);
        usuario(4, "Tecnico Uno", "tecnico1@teqruta.cl", "TECNICO", 2);
        usuario(5, "Tecnico Dos", "tecnico2@teqruta.cl", "TECNICO", 2);
        usuario(6, "Tecnico Tres", "tecnico3@teqruta.cl", "TECNICO", 3);

        vehiculo(1, 4, "BCDF12", "Camión de reparto", "EMPRESA", 90.0, 150.0, 12.0, 5);
        vehiculo(2, 5, "GHJK34", "Auto del técnico", "PARTICULAR", 70.0, 110.0, 8.0, null);
        vehiculo(3, 6, "LPRS56", "Camión liviano", "EMPRESA", 100.0, 170.0, 15.0, null);
    }

    private void usuario(int id, String nombre, String correo, String rol, Integer jefeId) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setNombre(nombre);
        u.setCorreo(correo);
        u.setRol(rol);
        u.setJefeId(jefeId);
        usuarios.save(u);
    }

    private void vehiculo(int id, int usuarioId, String patente, String descripcion, String tipo,
                          double combustible, double transporte, double extra, Integer ultimoUsuarioId) {
        Vehiculo v = new Vehiculo();
        v.setId(id);
        v.setUsuarioId(usuarioId);
        v.setPatente(patente);
        v.setDescripcion(descripcion);
        v.setTipo(tipo);
        v.setCostoCombustiblePorKmClp(combustible);
        v.setCostoTransportePorKmClp(transporte);
        v.setCostoExtraPorKgClp(extra);
        v.setUltimoUsuarioId(ultimoUsuarioId);
        vehiculos.save(v);
    }
}
