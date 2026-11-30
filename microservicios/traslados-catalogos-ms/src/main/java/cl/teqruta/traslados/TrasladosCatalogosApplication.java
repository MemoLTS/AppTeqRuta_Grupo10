package cl.teqruta.traslados;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Microservicio de traslados y catalogos (ubicaciones y tramos). Puerto 8082 (ver application.properties). */
@SpringBootApplication
public class TrasladosCatalogosApplication {
    public static void main(String[] args) {
        SpringApplication.run(TrasladosCatalogosApplication.class, args);
    }
}
