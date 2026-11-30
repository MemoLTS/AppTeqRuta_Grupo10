# Guía de estudio para la defensa individual (Parcial 5)

15 minutos por persona, sin IA. Los dos deben poder explicar **todo**. Practiquen cada punto en voz alta con el proyecto abierto.

## 0. Antes de entrar (checklist)
- [ ] Microservicios corriendo (`mvn spring-boot:run` en las dos carpetas) y `/api/v1/salud` responde en 8081 y 8082.
- [ ] Emulador abierto con la app instalada; `teqruta.apiToken` igual al `TEQRUTA_TOKEN` de los servicios.
- [ ] Android Studio abierto en el proyecto, GitHub y Trello abiertos en el navegador, APK y `.jks` a mano.
- [ ] Haber sincronizado una vez para que existan datos.

## 1. Arquitectura (qué decir)
- **MVVM**: `ui/screens` (Compose, solo dibuja y manda eventos) → `viewmodel` (estado en `StateFlow`, reglas de pantalla, permisos con `PoliticaAcceso`) → `data/RepositorioDatos` (fuente única de datos) → `Persistencia` (SQLite local) y `data/remoto` (REST).
- **Paquetes**: `model` (datos y reglas puras: costos, validadores), `data` (repositorio, SQLite), `data/remoto` (Retrofit, sincronización), `navigation`, `ui`.
- **Por qué dos microservicios**: `usuarios-vehiculos-ms` (quién y con qué vehículo) y `traslados-catalogos-ms` (dónde y cuánto: ubicaciones, tramos, traslados). Cada uno tiene su base y puede cambiar o escalar por separado. El segundo valida patente y dueño llamando al primero (`VehiculosRemotos`); si el primero cae, responde 503.
- **Offline primero**: la app siempre lee y escribe en SQLite; la sincronización es un paso aparte (`SincronizadorRest`).

## 2. Microservicios y endpoints (qué mostrar)
Capas de cada servicio: `web` (controladores y `ManejadorErrores`) → `servicio` (reglas, lanza `ReglaNegocioException` → 422) → `repositorio` (Spring Data JPA) → H2 en archivo. Tabla de endpoints en el README. Mostrar `GET /api/v1/salud` y un `GET` con el token (`curl -H "Authorization: Bearer secreto" localhost:8081/api/v1/vehiculos`).
Preguntas típicas: ¿qué es `PUT` idempotente? (crear o reemplazar por id; 201 la primera vez, 200 después). ¿Por qué 422? (dato válido en formato pero rechazado por regla de negocio). ¿Dónde se aplica combustible ≤ transporte? (servicio, `@Check` en la base y validación de la app).

## 3. Integración en vivo (demostración)
1. Con la app: crear un vehículo → *Sincronizar* → `GET /vehiculos` en el navegador/curl muestra el nuevo.
2. **Actualizar** el costo de un vehículo en la app → sincronizar → verificar en el servicio.
3. **Eliminar** un tramo desde Catálogos → *Sincronizar* → `GET /tramos` ya no lo trae (flujo: `CatalogoViewModel.eliminarTramo` → `RepositorioDatos.eliminarTramo` borra en SQLite y anota `tramo:ID` en `ColaEliminaciones` → `SincronizadorRest` paso 0 hace `DELETE`).
4. Apagar un servicio y sincronizar: la app dice "Sin conexión… datos guardados"; eliminar sin red y sincronizar después funciona porque la cola persiste en `SharedPreferences`.

## 4. RetrofitService (qué mostrar y explicar)
Archivos: `UsuariosRetrofitService.kt`, `TrasladosRetrofitService.kt` (microservicios) y `ClimaRetrofitService.kt` (API externa).
- Una interfaz con anotaciones (`@GET`, `@PUT("vehiculos/{id}")`, `@DELETE`, `@Path`, `@Body`, `@Url`, `@Query`); Retrofit genera la implementación.
- Funciones `suspend` que devuelven `Response<ResponseBody>`: así se leen el código HTTP y el cuerpo del error (`{"mensaje": ...}`) y el JSON se convierte con `MapeoJson` (org.json), sin conversor Gson.
- `ApiTeqRutaRetrofit` implementa `ApiTeqRuta` (interfaz que usa el sincronizador): traduce red, 401/403, 4xx, 5xx y JSON inválido a `ResultadoApi.Error` y nunca lanza excepciones. OkHttp agrega el token Bearer en un interceptor.
- **API externa vs microservicio**: la externa (Open-Meteo) es de terceros, sin token, solo lectura, se llama con `@Url` a dos servidores y **no toca la base local ni la sincronización**; si falla, solo no aparece la tarjeta del clima. Los microservicios son nuestros, con token, CRUD completo y datos persistentes.

## 5. Persistencia
**Room** sobre SQLite: `TeqRutaRoomDatabase` (entidades `*Entidad`, DAOs con `@Query`/`@Insert`/`@Update`, claves foráneas) y `BaseDatos`, que implementa `Persistencia`; `RepositorioDatos` mantiene `StateFlow` para que la UI se actualice sola. Los microservicios persisten en H2 de archivo (`./data/`), por eso los datos sobreviven al reinicio.

## 6. Pruebas (qué decir de lo mockeado)
- App (`./gradlew test`): ViewModels con `PersistenciaEnMemoria` y dispatcher de prueba; `SincronizadorRest` con `ApiFalsa` (simula respuestas y errores del servidor); `ApiTeqRutaRetrofit` contra un servidor HTTP local; `ClimaViewModel` con **MockK** (`mockk<ApiClima>()`, `coEvery`, `coVerify`).
- Microservicios (`mvn test`): MockMvc contra la base H2 en memoria; el cliente de usuarios se mockea con `@MockBean VehiculosRemotos`.
- Cobertura: `./gradlew jacocoReport` y `mvn test` (JaCoCo). Mostrar el informe y el porcentaje real.
- Mock = objeto falso programado para que la prueba no dependa de red ni base; fake = implementación simple en memoria.

## 7. APK firmada
Ver `docs/GUIA_APK_FIRMADA.md`: `.jks` + `keystore.properties` + `signingConfigs` → `./gradlew assembleRelease`. Explicar qué es el `.jks` (llave privada que identifica al autor; perderla impide actualizar la app) y por qué no se sube la clave.

## 8. GitHub y Trello
Mostrar historial de commits de ambos, ramas `feature/...`, y qué tarjetas hizo cada uno (`docs/PLANIFICACION_Y_COMMITS.md`). Cada uno debe poder explicar los commits propios.

## 9. Modificación en vivo: ensayen estos ejercicios
| Ejercicio | Dónde |
|---|---|
| Agregar un campo (p. ej. `observacion`) a Ubicación: modelo, SQLite (migración), JSON, microservicio y prueba | `Catalogos.kt`, `BaseDatos.kt`, `MapeoJson.kt`, `Ubicacion` + `UbicacionDto` + `UbicacionApiTest` |
| Agregar `GET /vehiculos/activos` en el microservicio con su prueba | `VehiculoController`, `VehiculoService`, `VehiculoApiTest` |
| Cambiar el límite de distancia de un tramo (1500 km) | `CatalogoService` y `ValidadorCatalogo`, y sus pruebas |
| Mostrar la sensación térmica o la humedad en la tarjeta del clima | parámetro `current` en `ClimaRetrofitService`, `Clima`, `ApiClimaRetrofit`, `TrasladoNuevoScreen` |
| Cambiar el token o la URL y demostrar el error 401 / sin conexión | `gradle.properties`, `ResultadoSincronizacion.mensaje()` |
| Escribir una prueba nueva para una regla ya existente | cualquier `*Test.kt` |
| Corregir un error a propósito (ej.: `eliminarTramo` no actualiza la lista) | `RepositorioDatos` + `EliminacionesTest` lo detecta |

## 10. Preguntas que suelen hacer
- ¿Qué pasa si dos celulares modifican el mismo registro? El servidor es la referencia: en la recepción gana lo del servidor, salvo lo que él rechazó.
- ¿Por qué Room y no SQLite directo? Room genera el SQL y el esquema (app/schemas), verifica las consultas al compilar y encapsula el acceso en DAOs. No usamos Gson: org.json bastó y Retrofit solo hace el transporte.
- ¿Cómo se evita enviar dos veces lo mismo? `AlmacenSync` guarda una clave con huella del contenido; solo se reenvía lo que cambió.
- ¿Qué pasa si eliminar falla con 5xx? Queda en la cola y no se "revive" al recibir datos, hasta que el servidor responda.
