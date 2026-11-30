# APK firmada de TeqRuta

## Qué hay en el repositorio
- `keystore/teqruta-release.jks`: almacén de claves (alias `teqruta`, RSA 2048, validez ~27 años).
- `keystore.properties.example`: plantilla con los datos de firma. **Copiarla como `keystore.properties`** (está en `.gitignore`).
- `app/build.gradle.kts`: bloque `signingConfigs { create("release") }` que lee `keystore.properties`; el `buildType release` lo usa si el archivo existe.

## Generar la APK
1. `cp keystore.properties.example keystore.properties` y completar las claves. El almacén se creó con la clave `teqruta2026`
   (clave de curso: cámbienla con `keytool -storepasswd` y `-keypasswd` si el repositorio es público y no quieren usar esa).
2. `./gradlew assembleRelease`
3. Resultado: `app/build/outputs/apk/release/app-release.apk` (firmada). Sin `keystore.properties` se genera `app-release-unsigned.apk`.
4. Verificar la firma: `apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk` (herramienta de `build-tools` del SDK).
5. En Android Studio también: *Build → Generate Signed App Bundle / APK → APK → elegir el .jks*.

## Crear su propio .jks (opcional)
```
keytool -genkeypair -v -keystore keystore/teqruta-release.jks -alias teqruta -keyalg RSA -keysize 2048 -validity 10000
```
Después actualizar `keystore.properties`. Guardar el .jks y las claves: sin ellos no se puede publicar una actualización de la app.

## Evidencia para la entrega (pegar aquí)
- [ ] Captura de `./gradlew assembleRelease` terminando con *BUILD SUCCESSFUL*.
- [ ] Captura de `apksigner verify --print-certs` mostrando el certificado (CN=Grupo 10 TeqRuta).
- [ ] Captura de la APK instalada y abierta en el emulador/celular.
- [ ] Captura del `.jks` en la carpeta `keystore/` (sin mostrar las claves).

> Importante: la APK solo funciona con la red de los microservicios si `teqruta.usuariosUrl` / `teqruta.trasladosUrl` apuntan a un
> servidor accesible desde el celular. Para la defensa, usen el emulador con los servicios en el mismo PC.
