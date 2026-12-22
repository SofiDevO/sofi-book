# sofi-book

<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="120" alt="Icono de sofi-book" />
</p>

Lector de ebooks para Android conectado a tu propio servidor [BookOrbit](https://bookorbit.app/).
Lee en EPUB, KEPUB, PDF y cómics (CBZ/CBR/CB7), con tu biblioteca, progreso,
logros, marcadores y subrayados sincronizados con el servidor.

## Características

### Lector
- **EPUB / KEPUB** con Readium: paginación, índice (TOC), salto por progreso.
- **PDF** y **cómics** (CBZ, CBR, CB7) con zoom y detección real del formato del
  archivo (hay cómics `.cbr` que en realidad son ZIP).
- **Temas de lectura**: Claro, Oscuro, Sepia, Obsidian, Catppuccin, Nord,
  Gruvbox, Dracula y Rosé Pine.
- Ajustes de tamaño de letra, interlineado y márgenes, en vivo.
- **Gestos**: toca los bordes para pasar página, el centro para mostrar u
  ocultar las barras; arrastra en el borde izquierdo para el brillo y en el
  derecho para el tamaño de letra.
- **Animación de cambio de página**: page-curl en EPUB/KEPUB (siguiendo el
  dedo en vivo) y deslizamiento animado en cómics. Se puede activar o
  desactivar en los ajustes de lectura.
- **Caffeine**: mantiene la pantalla encendida solo mientras está activo.
- **Marcadores** y **subrayados** guardados en BookOrbit.

### Biblioteca y sincronización
- Inicia sesión contra tu servidor BookOrbit y explora por autores, series y
  géneros.
- **Descargas offline**: los libros descargados se leen sin conexión y el
  progreso se sincroniza al recuperar la conexión.
- Progreso de lectura unificado entre servidor y dispositivo (gana la posición
  más reciente), sesiones de lectura y estadísticas.

### Inicio y progreso
- Dashboard con widgets de BookOrbit: sigue leyendo, racha, meta de lectura,
  reto mensual, ritmo, ADN lector, diversidad, resumen de biblioteca,
  proyección anual, cita del día, joyas olvidadas y «te espera desde hace
  tiempo» (con miniatura).
- Pantalla de **Progreso** con estadísticas y logros.
- Caché local del dashboard para verlo también sin conexión.

## Uso

1. Instala la app (`sofi-book`).
2. Abre **Ajustes → Servidor** y escribe la URL de tu servidor BookOrbit
   (por ejemplo `https://tu-servidor/`).
3. Inicia sesión con tu cuenta en **Ajustes → Cuenta**.
4. Abre un libro desde **Inicio**, **Biblioteca** o **Descargas**.
5. Dentro del lector:
   - toque izquierdo/derecho: página anterior/siguiente;
   - toque central: barras;
   - desliza horizontal: pasar página con animación;
   - elige tema, letra y márgenes en la tuerca de ajustes;
   - el icono de café mantiene la pantalla encendida;
   - el icono de marcador guarda la posición en BookOrbit;
   - selecciona texto para **copiar** o **resaltar**.

## Ficha técnica

| | |
|---|---|
| Nombre | sofi-book |
| Paquete | `com.sofi.book` |
| Versión | 1.0.4 |
| Plataforma | Android 8.0 (API 26) o superior |
| SDK objetivo | API 35 |
| Lenguaje | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Arquitectura | Multi-módulo, MVVM, Hilt (DI) |
| Persistencia | Room (SQLite) + DataStore |
| Red | Retrofit + OkHttp + kotlinx.serialization |
| Lector | Readium Kotlin Toolkit (EPUB/PDF) |
| Imágenes | Coil |
| Servidor | BookOrbit autoalojado (API v3) |

## Compilar

Requiere JDK 17 y el Android SDK (API 35).

```bash
./gradlew :app:assembleDebug
```

La APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

Para la release firmada, crea `keystore.properties` en la raíz (queda fuera
de git):

```properties
storeFile=keystore/tu-release.keystore
storePassword=...
keyAlias=...
keyPassword=...
```

y ejecuta:

```bash
./gradlew :app:assembleRelease -x lintVitalRelease
```

## Créditos

- [Readium Kotlin Toolkit](https://github.com/readium/kotlin-toolkit) para la lectura de EPUB/PDF.
- [BookOrbit](https://github.com/bookorbit/bookorbit) como servidor de biblioteca.
