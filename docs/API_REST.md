# Contrato REST de TeqRuta (v1)

La app sigue funcionando con su base SQLite local. El botón **Sincronizar con el servidor** (pantalla de inicio)
habla con un servidor por REST y sincroniza, en este orden:

1. **Envía** los usuarios y vehículos nuevos o modificados (primero usuarios, con sus jefes antes que sus técnicos).
2. **Envía** los traslados finalizados (el servidor ya conoce al técnico y su vehículo).
3. **Recibe** usuarios, ubicaciones, vehículos y tramos, y los guarda en la base local.

Usuarios y vehículos van **en ambos sentidos**; ubicaciones y tramos solo del servidor a la app (el servidor es su
referencia oficial). Si no hay red, no se pierde nada: todo queda en el teléfono y se envía en la próxima sincronización.

- Base: `http://<host>:<puerto>/api/v1/` (en el emulador, el PC es `10.0.2.2`). En producción debe ser **https**.
- Formato: JSON UTF-8. Enums por su nombre (`"EMPRESA"`, `"PENDIENTE_VALIDACION"`...).
- Autenticación: `Authorization: Bearer <token>` (si la app tiene un token configurado).
- Errores: cuerpo opcional `{"mensaje": "texto para mostrar"}`.

| Método y ruta | Qué hace | Respuestas |
|---|---|---|
| `GET /usuarios` | Lista de usuarios | 200 `[Usuario]` |
| `PUT /usuarios/{id}` | Crea o actualiza un usuario (**idempotente**) | 201 · 200 · 204 · 401/403 · 422 |
| `GET /ubicaciones` | Lista de ubicaciones | 200 `[Ubicacion]` |
| `GET /vehiculos` | Lista de vehículos | 200 `[Vehiculo]` |
| `PUT /vehiculos/{id}` | Crea o actualiza un vehículo (**idempotente**) | 201 · 200 · 204 · 401/403 · 422 |
| `GET /tramos` | Lista de tramos oficiales | 200 `[Tramo]` |
| `PUT /tecnicos/{tecnicoId}/traslados/{idLocal}` | Crea o actualiza un traslado (**idempotente**) | 201 creado · 200 actualizado · 204 · 401/403 · 422 |

Los `id` de ubicaciones, tramos y usuarios que entrega el servidor son **la referencia oficial**: los traslados los usan
(`origenId`, `destinoId`). Los vehículos se enlazan por **patente**.

## Objetos

```json
// Usuario (salt y hashClave opcionales al recibir; jefeId solo para técnicos)
{"id":4,"nombre":"Tecnico Uno","correo":"tecnico1@teqruta.cl","rol":"TECNICO","activo":true,
 "salt":"9f2c...","hashClave":"b71e...","jefeId":2}
// Ubicacion
{"id":3,"nombre":"Centro de Acopio Chillán","ciudad":"Chillán","direccion":"...","tipo":"CLIENTE","activa":true}
// Vehiculo (pertenece a un usuario por id; combustible <= transporte)
{"id":1,"usuarioId":4,"patente":"BCDF12","descripcion":"Camión de reparto","tipo":"EMPRESA",
 "costoCombustiblePorKmClp":90.0,"costoTransportePorKmClp":150.0,"activo":true}
// Tramo (vale en ambos sentidos)
{"id":2,"origenId":1,"destinoId":3,"distanciaKm":112.0,"peajeClp":3200,"activo":true}
```
**Usuario:** `rol` es `ADMINISTRADOR`, `JEFE_SERVICIO`, `TECNICO`, `CONDUCTOR` o `GERENCIA_FINANZAS`. `salt` y `hashClave` son la
contraseña ya protegida (PBKDF2 con sal): **la clave en texto nunca viaja**. Si el servidor no las envía, el teléfono
conserva las que ya tenía; un usuario nuevo sin ellas no puede iniciar sesión hasta que el administrador le defina una
clave. El correo es único: si el correo de un usuario recibido ya lo tiene otro usuario local, ese registro se rechaza.
Los usuarios no se borran, se desactivan (`activo: false`).

**Vehículo:** `usuarioId` es el usuario (técnico) dueño del vehículo; `costoCombustiblePorKmClp` es lo que gasta
en combustible por km y `costoTransportePorKmClp` lo que cobra por el transporte por km (es la base del costo de
cada traslado). **Regla: el combustible nunca puede ser mayor que el transporte** (iguales sí). Si el servidor entrega
un vehículo que no la cumple, la app lo informa como `RESPUESTA_INVALIDA` y no lo guarda.

`activo` / `activa` son opcionales (por defecto `true`). `tipo` de ubicación: `SEDE` | `CLIENTE`; de vehículo: `EMPRESA` | `PARTICULAR`.

### Traslado (app → servidor)
```json
{
  "idLocal": 7, "tecnicoId": 4, "patente": "BCDF12", "origenId": 1, "destinoId": 3,
  "inicioMs": 1763460600000, "finMs": 1763464200000, "distanciaKm": 125.0, "gastoVehiculoClp": null,
  "estado": "PENDIENTE_VALIDACION",
  "calculo": {"distanciaOficialKm":112.0,"distanciaDeclaradaKm":125.0,"costoPorKmClp":150.0,
              "costoDistanciaClp":16800,"peajeClp":3200,"costoTotalClp":20000,
              "desviacionPct":11.607142857142858,"hayDesviacion":true,"calculadoMs":1763464200000},
  "validadoPorId": null, "resueltoMs": null, "motivoRechazo": null
}
```
- `estado` enviado: `PENDIENTE_VALIDACION`, `VALIDADO` o `RECHAZADO` (los traslados `EN_CURSO` no se envían).
- **Idempotencia:** la llave es `(tecnicoId, idLocal)`. Reenviar el mismo traslado no lo duplica; la app lo
  reenvía cuando cambia de estado (por ejemplo, cuando el jefe lo valida).
- El servidor **puede recalcular** el costo con sus datos oficiales (cálculo centralizado): la app no sobrescribe
  su copia local con la respuesta.
- **Usuarios y vehículos:** la llave es el `id` de la ruta. El servidor debe validar lo mismo que la app y puede
  responder `422` con `{"mensaje": ...}` (por ejemplo: correo repetido, jefe inexistente, patente repetida, dueño que
  no es técnico o combustible mayor que transporte). Un registro rechazado **no se pisa** con la versión del servidor
  en esa sincronización (la edición local no se pierde) y se reintenta en la siguiente.
- Lo que la app recibe del servidor no se le vuelve a enviar.
- `422` en un traslado = el servidor rechaza ese traslado (patente inexistente, vehículo de otro usuario, estado no admitido, campos faltantes). La app
  lo cuenta como "con problemas", sigue con los demás y lo reintenta en la próxima sincronización.

## Cómo reacciona la app

| Situación | Resultado en la app |
|---|---|
| Sin red / servidor caído / tiempo agotado | `SIN_CONEXION`: se corta, datos intactos |
| 401 / 403 | `NO_AUTORIZADO`: se corta; revisar el token |
| Otro 4xx en un traslado | `ERROR_CLIENTE`: se cuenta y se sigue con el resto |
| 5xx | `ERROR_SERVIDOR`: se corta y muestra el detalle |
| 2xx con JSON que no se entiende | `RESPUESTA_INVALIDA`: se informa, la app no se cierra |

## Dos microservicios (Spring Boot)
El contrato v1 lo implementan dos servicios independientes, cada uno con su base H2 en archivo:

| Servicio | Puerto | Rutas |
|---|---|---|
| `usuarios-vehiculos-ms` | 8081 | `GET/PUT /usuarios[/{id}]`, `GET/PUT/DELETE /vehiculos[/{id}]`, `GET /vehiculos/patente/{patente}`, `GET /salud` |
| `traslados-catalogos-ms` | 8082 | `GET/PUT/DELETE /ubicaciones[/{id}]`, `GET/PUT/DELETE /tramos[/{id}]`, `PUT/GET /tecnicos/{tecnicoId}/traslados[/{idLocal}]`, `GET /salud` |

- `PUT` es idempotente: 201 si crea, 200 si actualiza. `DELETE`: 204 si elimina, 404 si no existe, 422 si está en uso (por ejemplo, una ubicación con tramos).
- Las reglas de negocio se validan en el servidor (422 con `{"mensaje": "..."}`): combustible ≤ transporte, dueño técnico, patente única, distancia 0–1500 km, peaje 0–200000, sin tramos duplicados, etc.
- `traslados-catalogos-ms` consulta `GET /vehiculos/patente/{patente}` en el otro servicio para validar patente y dueño; si no responde, devuelve **503**.
- Token Bearer en todo salvo `/salud` (propiedad `teqruta.token`, variable `TEQRUTA_TOKEN`).

## API externa (Open-Meteo)
No es de TeqRuta ni usa su token. La app consulta `geocoding-api.open-meteo.com/v1/search` y `api.open-meteo.com/v1/forecast`
con `ClimaRetrofitService` (ver `ApiClimaRetrofit`). Si falla, solo desaparece la tarjeta del clima.

## Configuración

En `gradle.properties` (o con `-P` al compilar):
```
teqruta.usuariosUrl=http://10.0.2.2:8081/api/v1/
teqruta.trasladosUrl=http://10.0.2.2:8082/api/v1/
teqruta.apiToken=secreto
```
`res/xml/network_security_config.xml` permite `http://` solo hacia `10.0.2.2`, `localhost` y `127.0.0.1` (emulador y desarrollo); cualquier otro servidor debe usar `https://`. Para un celular físico con la IP del PC hay que agregar esa IP en ese archivo.

## Servidor de referencia en Python (contrato anterior)
`python3 servidor_referencia/servidor.py --puerto 8080 --token secreto` implementa usuarios, vehículos y traslados sobre SQLite,
sin `PUT`/`DELETE` de ubicaciones/tramos ni `DELETE` de vehículos. Úsenlo solo para pruebas rápidas; los microservicios son los oficiales.

## Limitaciones conocidas
- **Credenciales:** `salt` y `hashClave` de todos los usuarios viajan por la red y quedan en cada teléfono (ya ocurría
  con la base local). Son hashes con sal, pero quien tenga el token y el tráfico podría intentar adivinar claves sin
  conexión, y quien controle el servidor puede fijar el rol y la clave de cualquier usuario. Usar **https** y proteger
  el token. Lo recomendable a futuro es que el inicio de sesión lo valide el servidor.
- **Conflictos:** gana el servidor. Si dos teléfonos editan el mismo usuario o vehículo entre sincronizaciones, queda la
  última versión que llegó al servidor. No hay resolución por campo ni historial.
- **Ids:** los ids de usuarios, vehículos, ubicaciones y tramos deben coincidir entre servidor y teléfono. Un vehículo
  con patente ya existente en el teléfono conserva su id local; un usuario con correo ya usado por otro id se rechaza.
  Conviene sincronizar **antes** de registrar datos reales.
- Si cambia de dueño un vehículo que ya tiene traslados, el servidor valida cada traslado contra el dueño actual.
- **Autenticación:** un token de la app, no un login por usuario. El inicio de sesión sigue siendo local.
- Si el servidor usa ids de ubicaciones/tramos distintos de los locales, los traslados ya registrados
  apuntarían a otros lugares: conviene sincronizar los catálogos **antes** de registrar traslados reales.
- No hay sincronización automática en segundo plano (WorkManager): es manual desde el botón.

## Campos nuevos de vehículo

`costoExtraPorKgClp` (número, opcional, 0..100000) y `ultimoUsuarioId` (entero o null, FK a usuarios) en `POST/PUT /vehiculos` y en las respuestas.
