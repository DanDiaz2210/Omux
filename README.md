# OmaLauncher

Launcher minimalista para Android inspirado en **Omarchy** y **One Dark Pro**, diseñado para uso ágil con una sola mano, estética de terminal limpia y soporte real para perfiles **Personal y Trabajo** en paralelo.

## Funciones principales

- **5 temas integrados estilo Omarchy:** *One Dark Pro* (por defecto), *Everforest*, *Gruvbox Dark*, *Catppuccin Mocha* y *Tokyo Night*, con persistencia en `config.json` y barras del sistema sincronizadas.
- **Dual perfil real (Personal y Trabajo en paralelo):** utiliza `LauncherApps` y `UserManager` para listar y abrir apps de ambos perfiles sin llamar nunca a `requestQuietModeEnabled` ni pausar/desactivar el perfil laboral. Cambio manual mediante el switcher inferior (`1 · Personal` | `2 · Trabajo`) o swipe horizontal (`HorizontalPager`).
- **Fondos minimalistas, galería y blur:**
  - 3 variantes PNG minimalistas integradas por cada tema (*Glow / Viñeta*, *Grid / Terminal*, *Formas / Ondas*).
  - Selección desde **Galería** (`PickVisualMedia`) con selector de destino (**Pantalla principal**, **Pantalla de bloqueo** o **Ambas pantallas**) y soporte para el **fondo real del sistema** (Android / One UI).
  - Control deslizante de opacidad del velo (`0%–100%`) detrás del inicio y desenfoque (`blur` en Android 12+) al abrir el cajón de apps.
- **Modos de iconos personalizables:** soporte real para **Icon Packs** instalados (`appfilter.xml`), modos sin círculos (**Glifo**, **Contorno**), **`SOFT_DARK`** (colores reales atenuados/suavizados), **Adaptativo al tema**, **Monocromático** y **Original**, con caché local en disco.
- **Gestos pensados para una mano:**
  - **Swipe horizontal** en Inicio para alternar entre Personal y Trabajo.
  - **Swipe hacia arriba** en Inicio para abrir el cajón de apps del perfil activo.
  - **Swipe hacia abajo** en el encabezado o estando al tope de la lista para cerrar el cajón de apps.
  - **Doble toque** en el espacio vacío del Inicio para bloquear la pantalla al instante (`LockScreenAccessibilityService`).
- **Pausa selectiva y dotfiles (`config.json`):** cuenta regresiva opcional (por defecto `5s`) solo en paquetes elegidos por ti, además de exportación e importación de `config.json`.

## Requisitos

- **Android 8.0 (API 26)** o superior.
- **Android 9.0 (API 28)** o superior para el bloqueo de pantalla con doble toque (`GLOBAL_ACTION_LOCK_SCREEN`).
- **Android 12 (API 31)** o superior para el efecto `blur` en el cajón de aplicaciones.

## Instalación desde GitHub Releases

1. Descarga `OmaLauncher.apk` (y opcionalmente `SHA256SUMS.txt`) directamente desde [GitHub Releases](https://github.com/DanDiaz2210/OmaLauncher/releases).
2. Verifica opcionalmente el hash **SHA-256** (ver sección siguiente).
3. Abre el archivo `.apk` en tu teléfono Android (o instálalo por ADB con `adb install -r OmaLauncher.apk`) y selecciona **OmaLauncher** como app de inicio predeterminada en *Ajustes → Aplicaciones → Elegir aplicaciones predeterminadas → App de inicio*.

> **Nota sobre instalación fuera de Google Play:** Al instalar el APK de forma directa, Android o la capa del fabricante pueden pedir habilitar la instalación desde orígenes desconocidos y, en algunos dispositivos (por ejemplo Samsung con **Bloqueo automático** o **Google Play Protect**), solicitar desactivar temporalmente esa protección o confirmar **Instalar de todas formas** para completar la instalación.

## Habilitar "Permitir ajustes restringidos" (Android 13+ / Samsung One UI)

Al instalar una app mediante APK fuera de Google Play, Android restringe por defecto la activación de servicios de accesibilidad (necesario únicamente para el **doble toque para bloquear pantalla**):

1. Abre **OmaLauncher** y realiza doble toque en el espacio vacío (o toca **Doble toque para bloquear** en el panel de temas) e intenta activar **OmaLauncher · Bloqueo doble toque** en *Accesibilidad → Aplicaciones instaladas* para que Android registre la solicitud.
2. Ve a **Ajustes → Aplicaciones → OmaLauncher** (Información de la aplicación).
3. Toca el menú de tres puntos (`⋮`) en la esquina superior derecha y selecciona **Permitir ajustes restringidos** (confirma con huella o PIN).
   - *Nota para Samsung One UI:* si la opción **Permitir ajustes restringidos** aparece deshabilitada o no aparece a la primera, toca **Forzar detención** en la misma pantalla de información de la app, vuelve a abrir el menú `⋮` y habilita **Permitir ajustes restringidos**.
4. Regresa a **Ajustes → Accesibilidad → Aplicaciones instaladas → OmaLauncher · Bloqueo doble toque** y activa el interruptor.

> `LockScreenAccessibilityService` tiene `canRetrieveWindowContent="false"` y `canPerformGestures="false"`; no lee ni recopila contenido de tu pantalla y únicamente ejecuta `GLOBAL_ACTION_LOCK_SCREEN`.

## Verificación de integridad (SHA-256)

Compara el hash del APK descargado con el publicado en las notas de cada Release:

```bash
# Linux / macOS
sha256sum OmaLauncher.apk
```

```powershell
# Windows (PowerShell)
Get-FileHash .\OmaLauncher.apk -Algorithm SHA256
```

## Compilación local (Release)

1. Copia [keystore.properties.example](keystore.properties.example) como `keystore.properties` (ignorado por Git) y completa los datos de tu keystore, o define las variables de entorno `OMALAUNCHER_STORE_FILE`, `OMALAUNCHER_STORE_PASSWORD`, `OMALAUNCHER_KEY_ALIAS` y `OMALAUNCHER_KEY_PASSWORD`.
2. Compila el APK firmado:

```bash
./gradlew clean assembleRelease
```

El APK firmado se genera en `app/build/outputs/apk/release/app-release.apk`.
