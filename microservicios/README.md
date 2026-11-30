# Microservicios TeqRuta (Spring Boot 3.3 / Java 17)

| Servicio | Puerto | Base de datos | Responsabilidad |
|---|---|---|---|
| `usuarios-vehiculos-ms` | 8081 | H2 archivo `./data/usuarios` | usuarios, jefes, vehículos y sus reglas de costo |
| `traslados-catalogos-ms` | 8082 | H2 archivo `./data/traslados` | ubicaciones, tramos y traslados (valida la patente en el servicio 1) |

## Ejecutar
```
cd usuarios-vehiculos-ms  && TEQRUTA_TOKEN=secreto mvn spring-boot:run
cd traslados-catalogos-ms && TEQRUTA_TOKEN=secreto mvn spring-boot:run     # USUARIOS_URL=http://localhost:8081/api/v1 por defecto
```
Sin `TEQRUTA_TOKEN` no se exige autenticación (solo para desarrollo). La primera vez se cargan datos de ejemplo (`teqruta.seed=true`).
Consola H2 no habilitada; para mirar los datos usar los `GET` o `/api/v1/salud`.

## Probar
`mvn test` en cada carpeta (usa H2 en memoria). Informe de cobertura: `target/site/jacoco/index.html` (se genera con `mvn test`).
Contrato: `../docs/API_REST.md`.
