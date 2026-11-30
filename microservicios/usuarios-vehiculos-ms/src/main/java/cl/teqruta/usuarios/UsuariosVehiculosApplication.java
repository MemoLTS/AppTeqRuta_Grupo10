package cl.teqruta.usuarios;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Microservicio de usuarios y vehiculos. Puerto 8081 (ver application.properties). */
@SpringBootApplication
public class UsuariosVehiculosApplication {
    public static void main(String[] args) {
        SpringApplication.run(UsuariosVehiculosApplication.class, args);
    }
}
