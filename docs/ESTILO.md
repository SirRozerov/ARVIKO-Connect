# Guía de estilo de ARVIKO Connect

Colores tomados de ARVIKO Shop (`Marca` en `core/designsystem/Tema.kt`). Sin violeta.

| Uso | Color |
|---|---|
| Azul de marca (botón principal, cajas de icono) | `#0A6CFF` |
| Azul claro (degradado de las cajas de icono, foco) | `#3D8BFF` |
| Cian «órbita» (puntito de las cajas, acento en oscuro) | `#1BFBFD` |
| Fondo oscuro | `#01020B` |
| Oro (detalles y logros) | `#FFC850` |

## Reglas

- Un solo botón principal por pantalla: sólido `#0A6CFF` con texto blanco (`BotonPrincipal`).
- Cajas de icono de sección: degradado azul → azul claro, icono blanco y un punto cian arriba a la derecha.
- Tarjetas: borde fino azul al 22 %; la tarjeta abierta se marca con el acento (cian en oscuro, azul en claro).
- Avisos de «en prueba» o de cuidado: pastilla con los colores de aviso del tema (`ConnectTheme.estado.aviso`).
- Icono y mascota: cuerpo azul `#2496FF`, pico y antena en cian; la bolita de la antena es azul claro.

## Estado

- Ajustes: con este estilo (14 dic 2026).
- Negro puro en toda la app (15 dic 2026): tarjetas azul noche sin borde (`bordeTarjeta`), iconos sueltos en cian (`CajaIcono`, `IconoEnCaja`), lo elegido se marca en cian (`acentoElegido`) y los encabezados con subtítulo llevan a ARVIKO. Se activa con `esNegroPuro()`.
