# Planificación sugerida (Trello + GitHub) – TeqRuta

> Esta es una guía para el equipo. Los commits y tarjetas deben hacerlos ustedes
> (la rúbrica evalúa actividad real y distribuida entre ambos integrantes).

## Tablero Trello (listas: Por hacer / En curso / Finalizado)
| Tarjeta | Responsable sugerido | Parte |
|---|---|---|
| Configuración inicial del proyecto + MVVM | Integrante 1 | 1 |
| Tema, AppScaffold y navegación (Screen / NavigationEvent) | Integrante 1 | 1 |
| Login, usuarios, roles y PoliticaAcceso | Integrante 1 | 1 |
| Pantalla Home adaptable (Window Size Classes) según rol | Integrante 2 | 1 |
| Modelo de dominio (vehículos, ubicaciones, tramos, tarifa, traslados) | Integrante 1 | 1 |
| Cálculo de costos centralizado + pruebas unitarias | Integrante 1 | 1 |
| Registro de traslados del técnico (iniciar y finalizar) con validaciones | Integrante 2 | 1 |
| Lista de traslados y validación del jefe de servicio | Integrante 2 | 1 |
| Reporte de costos por cliente, técnico y vehículo | Integrante 2 | 1 |
| Catálogos del administrador (vehículos, ubicaciones, tramos, tarifa) | Ambos | 1 |
| Persistencia local (Room) y trabajo sin conexión | Integrante 1 | 2 |
| Sincronización automática al recuperar señal (WorkManager) | Integrante 1 | 2 |
| Fuente pública de precios de combustible | Integrante 2 | 2 |
| Animaciones y retroalimentación visual | Ambos | 3 |
| README, capturas y revisión final | Ambos | 3 |

> Cámara y galería (que figuraban en el plan anterior) no aparecen en el caso TeqRuta: confirmar con el docente si la rúbrica las exige.

## Ramas y commits sugeridos para la Parte 1
- `main`: `Inicio de proyecto + estructura base MVVM`
- `feature/navegacion`: `Agrega rutas tipadas, NavigationEvent y MainViewModel`
- `feature/navegacion`: `Agrega AppScaffold con menú según el rol`
- `feature/usuarios-roles`: `Agrega login, usuarios, roles y PoliticaAcceso`
- `feature/dominio`: `Agrega vehículos, ubicaciones, tramos, tarifa y traslados`
- `feature/costos`: `Agrega CalculadoraCostos con registro auditable y pruebas`
- `feature/traslados-tecnico`: `Agrega registro de inicio y fin de traslado con validaciones`
- `feature/validacion-jefe`: `Agrega lista de traslados y validación o rechazo por el jefe`
- `feature/reportes`: `Agrega reporte de costos por cliente, técnico y vehículo`
- `feature/catalogos`: `Agrega mantenedores del administrador`

---
# Parcial 4 (encargo) y Parcial 5 (defensa): tablero y commits

## Tarjetas adicionales de Trello (listas: Por hacer / En curso / En revisión / Finalizado)
| Tarjeta | Responsable sugerido |
|---|---|
| Microservicio usuarios-vehiculos (modelo, servicio, controladores, H2) | Integrante 1 |
| Microservicio traslados-catalogos (ubicaciones, tramos, traslados, validación entre servicios) | Integrante 2 |
| Pruebas MockMvc de cada microservicio | cada autor de su servicio |
| Cliente Retrofit (`*RetrofitService`, `ApiTeqRutaRetrofit`) | Integrante 1 |
| Sincronización: catálogos y cola de eliminaciones | Integrante 2 |
| API externa Open-Meteo: `ClimaRetrofitService`, `ClimaViewModel` y tarjeta en la UI | Integrante 2 |
| Eliminar desde Catálogos (UI con confirmación + avisos) | Integrante 1 |
| Pruebas unitarias con MockK y cobertura JaCoCo ≥ 80 % | Ambos |
| Firma de la APK (`.jks`, `signingConfigs`) y capturas | Integrante 1 |
| README (rúbrica) y guía de defensa | Ambos |
| Ensayo de defensa y ejercicios de modificación en vivo | Ambos |

## Ramas y commits sugeridos
- `feature/ms-usuarios-vehiculos`: `Agrega microservicio de usuarios y vehículos con H2` · `Agrega pruebas MockMvc de vehículos`
- `feature/ms-traslados-catalogos`: `Agrega microservicio de ubicaciones, tramos y traslados` · `Valida patente consultando al servicio de usuarios`
- `feature/retrofit`: `Reemplaza el cliente HTTP por Retrofit con un RetrofitService por microservicio`
- `feature/sync-catalogos`: `Sincroniza ubicaciones y tramos y envía eliminaciones pendientes`
- `feature/api-clima`: `Consume Open-Meteo con Retrofit y muestra el clima del destino`
- `feature/firma-apk`: `Configura signingConfigs y agrega keystore`
- `test/cobertura`: `Agrega MockK y JaCoCo; sube cobertura de la lógica`
Cada integrante debe tener commits propios en app **y** en microservicios (la rúbrica los revisa por separado); hagan *pull request*
entre ramas para que quede evidencia de revisión.
