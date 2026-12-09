#!/usr/bin/env python3
"""
Genera el icono de ARVIKO Connect (adaptable, vectorial) y la animación de la pantalla de arranque.

Mismo estilo que el icono de ARVIKO Shop: fondo casi negro, círculo azul→cian con dos cortes, una
órbita inclinada que pasa por delante y por detrás de ARVIKO pixel-art y una estrella de cuatro
puntas. Sello de Connect: la antena violeta, ondas de señal y la órbita violeta→menta.

Los píxeles de ARVIKO salen del dibujo de la app (Mascota.kt) a través del test
MascotaTest.guardaLosPixelesDelIcono, que escribe capturas/mascota-icono.txt. Uso:
  ./gradlew :core:designsystem:testDebugUnitTest && python3 herramientas/icono.py
"""
import math, os
from collections import defaultdict

RAIZ = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(RAIZ, "app/src/main/res")
FONDO = "#01020B"; AZUL = "#1050FF"; CIAN = "#1BFBFD"; VIOLETA = "#8B6CFF"; MENTA = "#3FE0A0"
OJO = "#01020B"; MEJILLA = "#FF8CAA"

pix = []
for l in open(os.path.join(RAIZ, "capturas/mascota-icono.txt")):
    x, y, c = l.split(); pix.append((int(x), int(y), c))
xs = [p[0] for p in pix]; ys = [p[1] for p in pix]
# ARVIKO ocupa unos 40 de los 108 dp; centrado y un poco arriba (la órbita pasa por debajo).
ESC = 1.7
cx = (min(xs) + max(xs) + 1) / 2; cy = (min(ys) + max(ys) + 1) / 2
TX = 54 - cx * ESC; TY = 53 - cy * ESC
# Bolita de la antena (para centrar las ondas), en coordenadas del icono.
violeta = [(x, y) for x, y, c in pix if c.upper() == VIOLETA]
ANT_X = TX + ESC * (sum(x for x, _ in violeta) / len(violeta) + 0.5)
ANT_Y = TY + ESC * (sum(y for _, y in violeta) / len(violeta) + 0.5)

def cuadros(lista):
    return "".join(f"M{x},{y}h1v1h-1z" for x, y in lista)

def mascota(mono=False):
    por_color = defaultdict(list)
    for x, y, c in pix:
        if mono:
            if c.upper() in (OJO, MEJILLA): continue  # ojos y mejillas quedan como huecos
            c = "#FFFFFF"
        por_color[c.upper()].append((x, y))
    paths = "\n".join(f'            <path android:fillColor="{c}" android:pathData="{cuadros(l)}" />' for c, l in por_color.items())
    return (f'        <group android:name="arviko" android:translateX="{TX:.2f}" android:translateY="{TY:.2f}"\n'
            f'            android:scaleX="{ESC}" android:scaleY="{ESC}">\n{paths}\n        </group>')

def polilinea(puntos):
    return "M" + "L".join(f"{x:.2f},{y:.2f}" for x, y in puntos)

def arco(cx, cy, rx, ry, giro, desde, hasta, pasos=48):
    g = math.radians(giro); out = []
    for k in range(pasos + 1):
        t = desde + (hasta - desde) * k / pasos
        x = rx * math.cos(t); y = ry * math.sin(t)
        out.append((cx + x * math.cos(g) - y * math.sin(g), cy + x * math.sin(g) + y * math.cos(g)))
    return polilinea(out)

def degradado(a, b, x0=22, y0=22, x1=86, y1=86):
    return (f'<aapt:attr name="android:strokeColor"><gradient android:type="linear" android:startX="{x0}" '
            f'android:startY="{y0}" android:endX="{x1}" android:endY="{y1}" android:startColor="{a}" android:endColor="{b}" /></aapt:attr>')

def trazo(d, ancho, color, mono, nombre=None, alfa=None):
    n = f' android:name="{nombre}"' if nombre else ""
    al = f' android:strokeAlpha="{alfa}"' if alfa is not None else ""
    if mono or not color.startswith("<"):
        c = "#FFFFFF" if mono else color
        return f'        <path{n} android:pathData="{d}" android:strokeColor="{c}" android:strokeWidth="{ancho}" android:strokeLineCap="round"{al} />'
    return f'        <path{n} android:pathData="{d}" android:strokeWidth="{ancho}" android:strokeLineCap="round"{al}>\n            {color}\n        </path>'

def estrella(x, y, r):
    pts = []
    for k in range(4):
        a0 = k * math.pi / 2 - math.pi / 2; pts.append((x + r * math.cos(a0), y + r * math.sin(a0)))
        a1 = a0 + math.pi / 4; pts.append((x + r * 0.24 * math.cos(a1), y + r * 0.24 * math.sin(a1)))
    return polilinea(pts) + "Z"

def primer_plano(mono=False, ondas_alfa=1):
    circ = degradado(AZUL, CIAN)
    orb = degradado(VIOLETA, MENTA, 22, 60, 86, 48)
    C = (54, 54)
    partes = [
        # Círculo exterior con dos cortes, como el logo de la familia.
        trazo(arco(*C, 31, 31, 0, math.radians(-60), math.radians(150)), 1.6, circ, mono),
        trazo(arco(*C, 31, 31, 0, math.radians(165), math.radians(285)), 1.6, circ, mono),
        # Órbita inclinada: la mitad de atrás va antes que ARVIKO.
        trazo(arco(54, 63, 32, 10, -20, math.pi * 1.06, math.pi * 1.94), 2.4, orb, mono),
        mascota(mono),
        trazo(arco(54, 63, 32, 10, -20, math.pi * 0.06, math.pi * 0.94), 2.4, orb, mono),
        # Ondas de señal a la izquierda de la antena; la estrella va en el corte del círculo (sello de Connect).
        trazo(arco(ANT_X, ANT_Y, 6, 6, 0, math.radians(-170), math.radians(-120), 12), 1.3, VIOLETA if not mono else "", mono, "onda1", ondas_alfa),
        trazo(arco(ANT_X, ANT_Y, 10, 10, 0, math.radians(-172), math.radians(-118), 16), 1.3, VIOLETA if not mono else "", mono, "onda2", ondas_alfa),
        f'        <path android:name="estrella" android:fillColor="{"#FFFFFF" if mono else MENTA}" android:pathData="{estrella(66.5, 25, 4.6)}" />',
    ]
    if mono:
        # El monocromo va más simple: sin órbita, que en un solo color tapa la silueta de ARVIKO.
        partes = [p for k, p in enumerate(partes) if k not in (2, 4)]
    cuerpo = "\n".join(partes)
    return f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Generado por herramientas/icono.py: no editar a mano. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
{cuerpo}
</vector>
'''

def fondo():
    return f'''<?xml version="1.0" encoding="utf-8"?>
<!-- Generado por herramientas/icono.py: fondo casi negro de la familia con un halo violeta suave. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">
    <path android:pathData="M0,0h108v108h-108z" android:fillColor="{FONDO}" />
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient android:type="radial" android:centerX="54" android:centerY="50" android:gradientRadius="40"
                android:startColor="#3A8B6CFF" android:endColor="#008B6CFF" />
        </aapt:attr>
    </path>
</vector>
'''

ADAPTABLE = '''<?xml version="1.0" encoding="utf-8"?>
<!-- Icono adaptable de ARVIKO Connect: ARVIKO con su antena violeta, en el estilo de los iconos ARVIKO. -->
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
'''

# Arranque: ARVIKO da un saltito y las ondas de la antena se encienden una tras otra (0,9 s).
SPLASH = '''<?xml version="1.0" encoding="utf-8"?>
<!-- Generado por herramientas/icono.py. Android quita la animación si el sistema tiene las animaciones quitadas. -->
<animated-vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt"
    android:drawable="@drawable/ic_splash_vector">
    <target android:name="arviko">
        <aapt:attr name="android:animation">
            <set>
                <objectAnimator android:propertyName="translateY" android:duration="220" android:startOffset="80"
                    android:valueFrom="{ty}" android:valueTo="{ty_arriba}" android:interpolator="@android:interpolator/decelerate_quad" />
                <objectAnimator android:propertyName="translateY" android:duration="220" android:startOffset="300"
                    android:valueFrom="{ty_arriba}" android:valueTo="{ty}" android:interpolator="@android:interpolator/accelerate_quad" />
            </set>
        </aapt:attr>
    </target>
    <target android:name="onda1">
        <aapt:attr name="android:animation">
            <objectAnimator android:propertyName="strokeAlpha" android:duration="200" android:startOffset="450"
                android:valueFrom="0" android:valueTo="1" />
        </aapt:attr>
    </target>
    <target android:name="onda2">
        <aapt:attr name="android:animation">
            <objectAnimator android:propertyName="strokeAlpha" android:duration="200" android:startOffset="650"
                android:valueFrom="0" android:valueTo="1" />
        </aapt:attr>
    </target>
</animated-vector>
'''

def escribir(ruta, texto):
    ruta = os.path.join(RES, ruta); os.makedirs(os.path.dirname(ruta), exist_ok=True)
    open(ruta, "w").write(texto); print("escrito", os.path.relpath(ruta, RAIZ))

escribir("drawable/ic_launcher_foreground.xml", primer_plano())
escribir("drawable/ic_launcher_monochrome.xml", primer_plano(mono=True))
escribir("drawable/ic_launcher_background.xml", fondo())
escribir("drawable/ic_splash_vector.xml", primer_plano(ondas_alfa=0))
escribir("drawable/splash_animado.xml", SPLASH.format(ty=f"{TY:.2f}", ty_arriba=f"{TY - 4:.2f}"))
escribir("mipmap-anydpi-v26/ic_launcher.xml", ADAPTABLE)
escribir("mipmap-anydpi-v26/ic_launcher_round.xml", ADAPTABLE)
