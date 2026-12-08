# ARVIKO Connect

App Android **libre, gratuita y sin anuncios** para gestionar los servicios de ETECSA en Cuba: saldo y planes por USSD, transferencias, compras guiadas por los canales oficiales y cuentas Nauta.

> **ARVIKO no es una app oficial de ETECSA ni está afiliada a ella.** Los precios y códigos son orientativos: confírmalos en los canales oficiales.

## Principios

- **Tus datos no salen del teléfono.** Sin servidores propios, sin analíticas, sin rastreo.
- **ARVIKO nunca compra ni paga por ti.** Toda compra termina en `*133#` o en una app oficial (Transfermóvil, MiTransfer, EnZona…).
- **Contraseñas cifradas** con el almacén de claves de Android. El PIN de transferencia no se guarda.
- **Código abierto** bajo GPL-3.0.

## Estado

En desarrollo (Fase 4, hito H0). Lo que hay hoy:

| Módulo | Qué hace | Estado |
|---|---|---|
| `core/model` | Tipos de dominio (saldos, cantidades, consultas) | ✓ |
| `core/common` | Números Cubacel, plantillas USSD seguras, redacción de secretos | ✓ con tests |
| `core/catalog` | Catálogo de códigos, planes y canales oficiales, con fuente y fecha de cada dato | ✓ v1 con validación |
| `core/parser` | Lectura de respuestas USSD | **Provisional**: faltan textos reales de ETECSA |

Los módulos Android (interfaz, telefonía, Nauta) llegan en los siguientes hitos.

## Compilar y probar

Requiere JDK 17 o superior.

```
./gradlew test
```

## Catálogo

`core/catalog/src/main/resources/catalogo.json` reúne códigos USSD, planes y canales. Cada dato lleva su `fuente_url` y `fuente_fecha`; los que aún no se han comprobado en Cuba llevan `verificado_campo: false`. Las correcciones con fuente son bienvenidas.

## Licencia

[GPL-3.0](LICENSE). Puedes usar, estudiar, modificar y redistribuir el código, pero cualquier versión modificada que distribuyas debe seguir siendo libre bajo la misma licencia.
