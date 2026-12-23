# Política de seguridad

## Cómo reportar una vulnerabilidad

No abras un issue público. Usa **«Report a vulnerability»** en la pestaña *Security* de este repositorio (aviso privado de GitHub).

Respondemos en un máximo de **72 horas**. Publicamos el aviso cuando la corrección ya está disponible.

## Qué nos interesa especialmente

- Cualquier forma de que la app envíe contraseñas Nauta o el PIN fuera del dispositivo, o los guarde sin cifrar.
- Fallos en la validación TLS del portal Nauta Wi-Fi.
- Componentes exportados o intents que permitan a otra app actuar en nombre de ARVIKO.
- Dependencias o pasos de compilación que rompan la reproducibilidad.

## Verificar que tu APK es auténtico

Las versiones oficiales se publican solo en la web del proyecto, en GitHub Releases y, si procede, en F-Droid. Todas van firmadas con la misma clave. Huella SHA-256 del certificado de firma:

`75:36:28:EA:89:56:DA:65:69:61:CE:42:7A:68:FA:DD:5D:31:91:34:0B:7C:53:4F:37:52:6B:A4:E6:C2:FF:A5`

Se comprueba con `apksigner verify --print-certs ARVIKO-Connect-X.Y.Z.apk`.
