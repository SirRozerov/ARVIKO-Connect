# Lanzar una versión de ARVIKO Connect

Objetivo: quien actualiza **no pierde nada** (cuentas Nauta con su contraseña, ajustes, frecuentes,
favoritos, historial). Android solo conserva los datos si el APK nuevo se instala **encima** del anterior.

## Copia de la llave (sin ella no hay actualizaciones)

Si se pierde `~/.config/arviko/connect-firma.jks` (o su `.properties` con las contraseñas), ninguna versión
nueva se podrá instalar encima: todo el mundo tendría que desinstalar y perdería sus datos.

- [x] Copia del `.jks` y del `.properties` fuera del laptop (nunca en el USB ADATA de 7 GB, que no es de Roz).
- Estado (16 dic 2026): Roz confirma que la llave está respaldada. Revisar la copia cada pocos meses.

## Antes de generar el APK

- [ ] **Misma llave.** El APK de entrega se firma solo con la llave de Connect
      (`~/.config/arviko/connect-firma.properties`). Sin ella, `assembleRelease` se para con un error.
      Huella SHA-256 esperada:
      `75:36:28:EA:89:56:DA:65:69:61:CE:42:7A:68:FA:DD:5D:31:91:34:0B:7C:53:4F:37:52:6B:A4:E6:C2:FF:A5`
- [ ] **Mismo applicationId:** `org.arviko.connect` (sin sufijos en release).
- [ ] **versionCode sube.** Es automático: número de commits de la rama (`git rev-list --count HEAD`).
      Generar siempre desde `main` actualizada (nunca desde un commit viejo). El build se para si no
      supera `app/ultimo-version-code-entregado.txt`, y también si la llave no tiene la huella oficial.
- [ ] **Base de datos.** Si cambian las tablas: subir `version` en `BaseConnect`, añadir la migración
      (AutoMigration o explícita) y guardar el esquema nuevo en `app/schemas/` (se genera al compilar).
      Nunca `fallbackToDestructiveMigration`.
- [ ] **Preferencias.** No renombrar claves de SharedPreferences sin migrarlas; los campos nuevos
      llevan valor por defecto.
- [ ] **Pruebas en verde:** `./gradlew test` (incluye `ActualizacionDatosTest`: abre la base de cada
      versión anterior con datos dentro y comprueba que todo sigue, también la contraseña cifrada).

## Comprobar el APK

```bash
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk   # huella de arriba
aapt2 dump badging app/build/outputs/apk/release/app-release.apk | head -3      # org.arviko.connect, versionCode, «ARVIKO Connect»
```

## Prueba de actualización (en un teléfono o emulador)

1. Instalar el APK anterior; crear una cuenta Nauta con contraseña, cambiar un ajuste, hacer una consulta.
2. `adb install -r` del APK nuevo (encima, sin desinstalar).
3. Abrir: la cuenta sigue y «Conectar» funciona sin escribir la contraseña; ajustes e historial siguen.

## Después

- [ ] Apuntar el `versionCode` entregado en `app/ultimo-version-code-entregado.txt` y hacer commit.
- [ ] Publicar `version.json` con el `versionCode` nuevo (aviso de versión dentro de la app).
- [ ] Actualizar `lanzamiento/connect/` (página, `version.json` y fotos), el README, las fotos de `img/` y la web (`connect/` en ARVIKO-Web: versión, tamaño, sha256 en Preguntas, `version.json`, fotos) para que ninguna quede con la versión anterior.
- [ ] Copias de Google y paso a otro teléfono: desactivados a propósito (`allowBackup=false` y
      `reglas_extraccion.xml`). Las contraseñas no salen del teléfono. Actualizar NO depende de eso.
