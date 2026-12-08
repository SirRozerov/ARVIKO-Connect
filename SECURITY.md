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

Las versiones oficiales se publican solo en la web del proyecto, en GitHub Releases y, si procede, en F-Droid. Todas van firmadas con la misma clave. La huella SHA-256 del certificado se publicará aquí con la primera versión.
