# TeqRuta – Traslados en terreno (TeqRuta Logística SpA)

**1. Nombre del proyecto:** TeqRuta – registro y costeo de traslados del personal técnico de TeqRuta Logística SpA
(DSY1105 – Desarrollo de Aplicaciones Móviles, CITT Concepción).

**2. Integrantes (Grupo 10):** _Integrante 1: Guillermo Schroeder ·

**3. Funcionalidades**
- App Android (Kotlin + Jetpack Compose, MVVM) con login por rol (técnico, conductor, jefe de servicio, gerencia, administrador), registro
  de traslados (iniciar y finalizar), validación del jefe, reportes de costo por cliente / técnico / vehículo y
  registro de usuarios y vehículos (administrador, jefes y gerencia) y mantención de ubicaciones y tramos (administrador): crear, editar, desactivar y **eliminar**.
- Funciona sin conexión con Room (SQLite) local y **sincroniza con dos microservicios Spring Boot** (usuarios-vehículos y
  traslados-catálogos), cada uno con su base de datos H2 en archivo.
- Consume una **API externa (Open-Meteo)** con Retrofit y muestra el clima de la ciudad de destino al iniciar un traslado.
- Pruebas unitarias (JUnit + MockK + JaCoCo) en la app y pruebas de integración (MockMvc) en cada microservicio.

**4. Endpoints usados**

| Origen | Método y ruta | Para qué |
|---|---|---|
| Microservicio 1 `usuarios-vehiculos-ms` (`:8081/api/v1`) | `GET /usuarios`, `PUT /usuarios/{id}` | sincronizar usuarios |
| | `GET /vehiculos`, `GET /vehiculos/patente/{patente}`, `PUT /vehiculos/{id}`, `DELETE /vehiculos/{id}` | CRUD de vehículos |
| | `GET /salud` (sin token) | estado y conteo de registros |
| Microservicio 2 `traslados-catalogos-ms` (`:8082/api/v1`) | `GET /ubicaciones`, `PUT /ubicaciones/{id}`, `DELETE /ubicaciones/{id}` | CRUD de ubicaciones |
| | `GET /tramos`, `PUT /tramos/{id}`, `DELETE /tramos/{id}` | CRUD de tramos |
| | `PUT /tecnicos/{tecnicoId}/traslados/{idLocal}`, `GET /tecnicos/{tecnicoId}/traslados` | enviar traslados finalizados |
| | `GET /salud` (sin token) | estado |
| **API externa** Open-Meteo | `GET https://geocoding-api.open-meteo.com/v1/search?name={ciudad}` | coordenadas de la ciudad |
| | `GET https://api.open-meteo.com/v1/forecast?latitude=..&longitude=..&current=temperature_2m,weather_code,wind_speed_10m` | clima actual |

Contrato completo (JSON, códigos de error, reglas) en `docs/API_REST.md`. Los microservicios usan token Bearer; la API
externa no necesita clave.

**5. Pasos para ejecutar**
1. Requisitos: JDK 17, Maven 3.9+, Android Studio (Ladybug o superior), emulador o celular con Android 8.0+.
2. Microservicios (dos terminales):
   `cd microservicios/usuarios-vehiculos-ms && TEQRUTA_TOKEN=secreto mvn spring-boot:run` y
   `cd microservicios/traslados-catalogos-ms && TEQRUTA_TOKEN=secreto mvn spring-boot:run`
   (cargan datos de ejemplo la primera vez; las bases quedan en `./data/`). Comprobar: `http://localhost:8081/api/v1/salud` y `:8082`.
3. App: en `gradle.properties` poner `teqruta.apiToken=secreto` (las URL por defecto `10.0.2.2:8081` y `:8082` apuntan al PC desde el
   emulador; en un celular físico usar `teqruta.usuariosUrl` y `teqruta.trasladosUrl` con la IP del PC y agregar esa IP en `app/src/main/res/xml/network_security_config.xml`). Abrir en Android Studio y ejecutar.
4. Iniciar sesión (usuarios de prueba más abajo) y pulsar **Sincronizar con el servidor** en el inicio.
5. Pruebas: `./gradlew test` (app), `./gradlew jacocoReport` (cobertura) y `mvn test` en cada microservicio.

**6. APK firmada y .jks:** `keystore/teqruta-release.jks` (alias `teqruta`) y la configuración de firma en `app/build.gradle.kts`.
Pasos y dónde pegar la captura en `docs/GUIA_APK_FIRMADA.md`. La APK se genera con `./gradlew assembleRelease`
(`app/build/outputs/apk/release/app-release.apk`).

> Seguimiento del trabajo: tablero Trello y commits por integrante en `docs/PLANIFICACION_Y_COMMITS.md`. Preparación de la
> defensa individual en `docs/GUIA_DEFENSA.md`.

## Qué hace cada perfil

| Perfil | Qué puede hacer |
|---|---|
| **Técnico de servicio** | Registra la orden con la patente de **uno de sus vehículos**, origen y destino, y al finalizar declara los km recorridos (con decimales) y, si quiere, el gasto del vehículo en pesos (opcional). Ve solo los suyos y el motivo si se rechaza alguno. No ve costos. Puede cotizar con sus vehículos. |
| **Conductor del camión** | Igual que el técnico: conduce el camión que se le asigna, registra el inicio y fin de sus traslados y ve solo los suyos. Tiene un jefe de servicio que los valida. |
| **Jefe de servicio técnico** | Ve los traslados de su equipo, los valida o rechaza (con motivo) y revisa las desviaciones. Ve el costo de cada traslado. **Registra y edita usuarios y vehículos.** |
| **Gerencia / Finanzas** | Ve todos los traslados y el costo real por cliente, técnico y vehículo. **Registra y edita usuarios y vehículos.** No valida ni registra traslados. |
| **Administrador** | Todo lo anterior de registro, más ubicaciones (centro de distribución y clientes), tramos (distancia y peaje) y **eliminar** registros. Cada vehículo se registra aparte y se **asigna a un usuario (técnico o conductor) por id**, con su patente, descripción, tipo (propio / asignado por la empresa), **costo de combustible por km**, **costo de transporte por km** y **costo extra por kg**; opcionalmente guarda el último usuario que lo usó. |

### Permisos por perfil

| Acción | Técnico / Conductor | Jefe de servicio | Gerencia | Administrador |
|---|:-:|:-:|:-:|:-:|
| Registrar traslados (iniciar / finalizar) | ✔ | | | |
| Ver traslados | los suyos | su equipo | todos | |
| Validar o rechazar traslados | | ✔ (su equipo) | | |
| Ver costos y reportes | | costo por traslado | ✔ | |
| **Registrar y editar usuarios** | | ✔ | ✔ | ✔ |
| **Registrar y editar vehículos** | | ✔ | ✔ | ✔ |
| Crear o editar cuentas de administrador | | | | ✔ (solo él) |
| Ubicaciones, tramos y eliminar registros | | | | ✔ |
| Cotizar pedidos | sus vehículos | ✔ | ✔ | ✔ |
| Ver el gráfico de desempeño y vehículos disponibles (Home) | | su equipo | todo | todo |

Las reglas viven en `PoliticaAcceso` y los ViewModels las vuelven a verificar, así que un perfil sin permiso no puede
hacer la operación aunque la pantalla no la oculte. Jefes y gerencia ven en "Vehículos" solo la lista de vehículos
(sin ubicaciones, tramos ni botón de eliminar), y en el selector de rol no aparece "Administrador".

## Cómo se calcula el costo
El técnico solo declara los kilómetros recorridos; el monto sale de datos oficiales y se calcula en un único lugar
(`CalculadoraCostos`):

```
costo por distancia = distancia oficial del tramo × costo de transporte por km del vehículo
costo total = costo por distancia + peajes del tramo
desviación  = (km declarados − distancia oficial) / distancia oficial     → se marca si supera ±10 %
```
Cada traslado guarda una copia de los datos usados (distancia, costo por km, peaje, resultado), de modo que
el cálculo se puede reconstruir aunque después cambie el costo por km. El gasto del vehículo declarado es informativo: se muestra en traslados y reportes, pero no altera el monto. Solo los traslados **validados** por el jefe
entran a los reportes.

## Flujo de un traslado
`En curso` → (el técnico finaliza) → `Por validar` → (el jefe) → `Validado` o `Rechazado`.
Un traslado no se edita ni se elimina una vez registrado, para mantener la trazabilidad.
Los catálogos (vehículos, ubicaciones, tramos) se pueden editar, desactivar o **eliminar** desde la pantalla Catálogos (con confirmación).
No se elimina lo que está en uso (un vehículo con traslados, una ubicación con tramos o traslados): en ese caso se desactiva.
Al eliminar, la próxima sincronización envía el `DELETE` al microservicio. Al iniciar un traslado, la app muestra el clima del destino (API externa).

## Usuarios de prueba

| ID | Nombre | Correo | Contraseña | Perfil / Rol | Jefe Asignado |
|---|---|---|---|---|---|
| 1 | Administrador TeqRuta | `admin@teqruta.cl` | `Admin123` | Administrador | N/A |
| 2 | Jefa Servicio Uno | `jefe1@teqruta.cl` | `Jefe1234` | Jefe de servicio | N/A |
| 3 | Jefe Servicio Dos | `jefe2@teqruta.cl` | `Jefe1234` | Jefe de servicio | N/A |
| 4 | Tecnico Uno | `tecnico1@teqruta.cl` | `Tecnico123` | Técnico | Jefa Servicio Uno (ID 2) |
| 5 | Tecnico Dos | `tecnico2@teqruta.cl` | `Tecnico123` | Técnico | Jefa Servicio Uno (ID 2) |
| 6 | Tecnico Tres | `tecnico3@teqruta.cl` | `Tecnico123` | Técnico | Jefe Servicio Dos (ID 3) |
| 7 | Gerencia Finanzas | `gerencia@teqruta.cl` | `Gerencia123` | Gerencia / Finanzas | N/A |
| 8 | Conductor Uno | `conductor1@teqruta.cl` | `Conductor123` | Conductor | Jefa Servicio Uno (ID 2) |
| 9 | Conductor Dos | `conductor2@teqruta.cl` | `Conductor123` | Conductor | Jefe Servicio Dos (ID 3) |

Las ubicaciones, distancias, peajes y vehículos precargados son **datos de ejemplo**:
el administrador debe reemplazarlos por los reales. Los datos se guardan en la base Room (SQLite) del dispositivo:
se crea y se carga con estos usuarios y datos de ejemplo **solo la primera vez** que se abre la app. Si el login dice
"Correo o contraseña incorrectos" con estos usuarios, el emulador tiene una base de una versión anterior: desinstalen la app
(o *Clear storage*) y ábranla de nuevo. La app borra sola la base antigua `teqruta.db` al abrirse.

## Vehículos y costos por km
- Los usuarios son independientes: no guardan datos del vehículo. Es el **vehículo** quien apunta a su usuario (`usuarioId`).
- Cada vehículo registra dos valores por km: lo que **gasta** en combustible y lo que **cobra** por el transporte.
- **Regla: el costo de combustible por km no puede ser mayor que el de transporte por km** (iguales sí). Se valida en el
  formulario del administrador, en la lectura del JSON del servidor y en los microservicios (con un `CHECK` en su tabla).
- El costo de un traslado usa el costo de **transporte** por km; el combustible queda registrado (y da el margen por km).
- Un técnico solo puede iniciar traslados con vehículos que le pertenecen.

## Patentes y vehículos
- La patente se convierte a **mayúsculas al escribirla** (también se quitan espacios y guiones, máx. 6 caracteres).
- El vehículo se registra aparte (administrador, jefe de servicio o gerencia) y la orden de traslado se asocia a él **por la patente**.
  Si la patente no existe o el vehículo está desactivado, la orden no se registra.

## Estructura
```
app/src/main/java/com/example/teqruta/
├── MainActivity.kt
├── data/         RepositorioDatos (fuente única de datos), Persistencia (interfaz), BaseDatos (Room), room/ (entidades, DAOs, base Room), DatosIniciales, AppContainer
│   └── remoto/   ApiTeqRuta (interfaz), ApiTeqRutaRetrofit (cliente), UsuariosRetrofitService y TrasladosRetrofitService
│                 (RetrofitService de los microservicios), ClimaRetrofitService + ApiClimaRetrofit (API externa),
│                 MapeoJson, SincronizadorRest, AlmacenSync, ResultadoApi
├── model/        Usuario, Rol/Permiso, PoliticaAcceso, Catalogos (Vehiculo, Ubicacion, Tramo),
│                 Traslado, CalculadoraCostos, ReporteCostos, validadores, formularios, HashContrasena
├── viewmodel/    MainViewModel (navegación), UsuarioViewModel (sesión y usuarios),
│                 TrasladoViewModel (registro y validación), CatalogoViewModel (administración),
│                 SincronizacionViewModel (sincronización REST)
├── navigation/   Screen, NavigationEvent, AppNavigation
└── ui/
    ├── components/  AppScaffold, CampoFormulario, SelectorDesplegable, SelectorRol, DialogoFormulario, MensajeCentrado
    ├── screens/     Login, Home, TrasladoNuevo, TrasladoFinalizar, Traslados, Reportes, Cotizador, Boletas, Catalogos, Usuarios, UsuarioForm
    ├── theme/       Color, Theme, Type
    └── utils/       Formato, WindowSizeUtils
app/src/test/        Pruebas unitarias en la JVM: modelo, repositorio, JSON, cliente REST, sincronización,
                     todos los ViewModel, datos iniciales, formatos y navegación
app/src/androidTest/ Pruebas instrumentadas de la base Room real (CRUD, claves foráneas, unicidad, eliminación, persistencia)
microservicios/      Dos microservicios Spring Boot: usuarios-vehiculos-ms (8081) y traslados-catalogos-ms (8082)
servidor_referencia/ Servidor REST de ejemplo (Python), ejecutable sin Maven: sirve para probar el contrato (68 pruebas)
keystore/            Almacén de claves .jks para firmar la APK
```

## Seguridad y datos personales
- Los permisos están en `PoliticaAcceso`: las pantallas la usan para mostrar u ocultar opciones y los ViewModels
  para rechazar la operación aunque la UI no la oculte. Un usuario desactivado pierde todos sus permisos.
- Contraseñas con hash PBKDF2-HMAC-SHA256 y sal aleatoria; el login no revela qué correos existen.
- Mínimo de datos personales (nombre y correo). Cada perfil ve solo lo necesario: el técnico lo suyo, el jefe su equipo.
- El técnico no ve costos ni la distancia oficial, para no sesgar lo que declara.

## Ejecutar
Ver "Pasos para ejecutar" arriba. El servidor Python de `servidor_referencia/` implementa solo el contrato anterior (usuarios, vehículos y traslados, sin `PUT`/`DELETE` de ubicaciones y tramos): sirve para pruebas rápidas sin Maven, pero para la entrega y la defensa usen los microservicios.

## Base de datos
- **En la app: Room sobre SQLite** (`data/room/`: entidades, DAOs y `TeqRutaRoomDatabase`; `BaseDatos` convierte entre entidades y modelos y
  carga los datos de ejemplo la primera vez). Archivo `teqruta_room.db`, con claves foráneas y `UNIQUE` (correo, patente); los datos
  sobreviven al cerrar la app. Al compilar, Room **genera el esquema SQL** (tablas, índices y claves foráneas) en `app/schemas/` (súbanlo a GitHub).
  Reglas como combustible ≤ transporte las validan los validadores del modelo y los microservicios (Room no soporta `CHECK`).
- **En los microservicios:** JPA/Hibernate sobre H2 en archivo (`./data/`); además Hibernate **genera un script SQL** con las tablas
  (`esquema-usuarios.sql` y `esquema-traslados.sql`, en la carpeta desde donde se ejecuta cada servicio).
- **En el servidor de referencia Python:** SQLite (`servidor_referencia/bd.py`); `GET /api/v1/salud` muestra cuántos registros tiene cada tabla.

## Pruebas
| Qué | Comando | Necesita |
|---|---|---|
| Unitarias de la app (modelo, ViewModels, repositorio, JSON, Retrofit, sincronización, clima; JUnit + MockK) | `./gradlew test` | solo el JDK; sin emulador ni internet |
| Cobertura de la lógica de la app (JaCoCo) | `./gradlew jacocoReport` → `app/build/reports/jacoco/jacocoReport/html/index.html` | idem |
| Microservicios (90 pruebas MockMvc + base H2 en memoria) | `mvn test` en cada carpeta de `microservicios/` (informe JaCoCo en `target/site/jacoco`) | JDK 17 y Maven |
| Base Room (SQLite) real de la app | `./gradlew connectedDebugAndroidTest` | emulador o dispositivo |
| Servidor de referencia Python (68 casos) | `cd servidor_referencia && python3 -m unittest -v` | Python 3 |

El cobertura objetivo es ≥ 80 % de la lógica (se excluyen pantallas Compose, navegación y clases generadas). **Anoten en el README
el porcentaje real que muestre su informe de JaCoCo.** El cliente Retrofit se prueba contra un servidor HTTP levantado dentro de la
propia prueba; la API de clima se simula con MockK en el ViewModel y con un servidor local en el cliente.

## Conexión con los microservicios
La sincronización, en orden: (0) envía las eliminaciones hechas en el teléfono (`DELETE`), (1) envía usuarios, vehículos,
ubicaciones y tramos nuevos o modificados (`PUT`, idempotente), (2) envía los traslados finalizados y (3) recibe usuarios,
ubicaciones, vehículos y tramos. El servidor es la referencia: gana en caso de conflicto, salvo registros que él mismo rechazó
(se informan y no se pisan). Si no hay red nada se pierde: las eliminaciones y los cambios quedan pendientes.
El microservicio de traslados valida la patente y su dueño consultando al de usuarios (responde 503 si no está disponible).
Para un servidor real cambiar `teqruta.usuariosUrl` / `teqruta.trasladosUrl` (cualquier host distinto de `10.0.2.2`/`localhost` debe ser `https://` (ver `network_security_config.xml`)).


## Vehículos y cotizador de pedidos

- Cada vehículo es **propio** (`PARTICULAR`) o **asignado por la empresa** (`EMPRESA`), tiene patente, un usuario asignado (clave foránea a `usuarios`) y, de forma **opcional**, el `ultimo_usuario_id` (clave foránea al último usuario que lo usó).
- Al registrar el vehículo se guardan sus costos: combustible por km, transporte por km y **extra por kg** (CLP/kg, opcional, 0 por defecto).
- Pantalla **Cotizar pedido** (menú y Home): se elige el vehículo, se ingresa el **kilometraje** (y el peso, opcional) y la app calcula:
  `combustible = km × costo combustible/km`, `recargo = kg × extra/kg`, `total = combustible + recargo` (CLP redondeado). El cálculo vive en `model/CotizadorPedido.kt`.
- Un técnico solo cotiza con sus vehículos. Supuesto: "extra por peso" se interpreta como CLP por kilogramo.
- La base Room pasó a versión 2 (destructiva): borra los datos del emulador/app instalada para regenerarla.
- El servidor Python de referencia no conoce los campos nuevos; los microservicios Spring sí.

## Rol Conductor

- Nuevo tipo de usuario `CONDUCTOR` ("Conductor del camión"): igual que el técnico, registra el inicio y fin de sus traslados, ve solo los suyos y depende de un jefe de servicio que los valida.
- Los vehículos se asignan a técnicos o conductores (`Rol.esOperativo`). En los datos de ejemplo, los dos camiones quedan asignados a los conductores `conductor1@teqruta.cl` y `conductor2@teqruta.cl` (clave `Conductor123`); el auto particular sigue con un técnico.
- Como la base Room de ejemplo cambió, borren los datos de la app en el emulador. Los microservicios aceptan el rol; sus datos de ejemplo no incluyen conductores, así que se crean al sincronizar desde la app.

## Pago al conductor y panel de desempeño

- **Boleta de pago:** tras calcular el costo, el botón "Generar boleta de pago" crea una boleta con número correlativo (`B-000001`…), fecha, quién la emite, vehículo, conductor asignado, kilómetros, peso y los montos (combustible, recargo, subtotal, pago al conductor y total). Se guarda en la tabla `boletas` de Room (copia de los datos del momento, sin claves foráneas: es un comprobante y no cambia si luego se edita el vehículo), se muestra como documento y se puede **compartir** como texto. La pantalla "Boletas emitidas" las lista: admin, jefes y gerencia ven todas; técnicos y conductores, solo las que emitieron. Las boletas no se editan ni se eliminan y no se sincronizan con el servidor. Documento académico con datos ficticios, no tributario. Código: `model/Boleta.kt` (`Boleta`, `DocumentoBoleta`), `BoletasScreen.kt`.
- **Pago aparte al conductor:** es un valor que se **ingresa en el formulario de cotización** (campo "Pago aparte al conductor (CLP, opcional)"); no está guardado en el vehículo. La cotización lo muestra en una línea aparte: `subtotal = combustible + recargo por peso`, `total = subtotal + pago al conductor`. En blanco equivale a $0. El cálculo está en `model/CotizadorPedido.kt`.
- **Gráfico en la página principal** (solo jefes de servicio, gerencia y administrador; permiso `VER_PANEL_DESEMPENO`): barras con los traslados por estado (en curso, por validar, validados, rechazados) y el porcentaje de aprobación, más una barra apilada con los vehículos **disponibles** (activos sin traslado en curso), **en uso** e **inactivos**. El jefe ve solo su equipo; gerencia y administrador ven todo. El cálculo está en `model/PanelDesempeno.kt` y el dibujo (Canvas, sin librerías externas) en `ui/components/GraficoDesempeno.kt`.
- La base Room está en versión 5 (migración destructiva: al actualizar se recrea sola con los datos de ejemplo). Si la app se cierra al abrir con el error "Room cannot verify the data integrity", desinstálenla del emulador o borren sus datos.
