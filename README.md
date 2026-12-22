# Omux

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
  - **Doble toque** en el espacio vacío del Inicio para bloquear la pantalla al instante (Administrador de dispositivo, `force-lock`).
- **Pausa selectiva y dotfiles (`config.json`):** cuenta regresiva opcional (por defecto `5s`) solo en paquetes elegidos por ti, además de exportación e importación de `config.json`.

## Requisitos

- **Android 8.0 (API 26)** o superior.
- **Cualquier versión soportada para el bloqueo con doble toque (`DevicePolicyManager.lockNow()`).
- **Android 12 (API 31)** o superior para el efecto `blur` en el cajón de aplicaciones.

## Instalación desde GitHub Releases

1. Descarga `Omux.apk` (y opcionalmente `SHA256SUMS.txt`) directamente desde [GitHub Releases](https://github.com/DanDiaz2210/Omux/releases).
2. Verifica opcionalmente el hash **SHA-256** (ver sección siguiente).
3. Abre el archivo `.apk` en tu teléfono Android (o instálalo por ADB con `adb install -r Omux.apk`) y selecciona **Omux** como app de inicio predeterminada en *Ajustes → Aplicaciones → Elegir aplicaciones predeterminadas → App de inicio*.

> **Nota sobre instalación fuera de Google Play:** Al instalar el APK de forma directa, Android o la capa del fabricante pueden pedir habilitar la instalación desde orígenes desconocidos y, en algunos dispositivos (por ejemplo Samsung con **Bloqueo automático** o **Google Play Protect**), solicitar desactivar temporalmente esa protección o confirmar **Instalar de todas formas** para completar la instalación.

## Bloqueo con doble toque (Administrador de dispositivo)

El doble toque usa el permiso de **Administrador de dispositivo** limitado a `force-lock` (`DevicePolicyManager.lockNow()`). **No usa accesibilidad**, por lo que apps bancarias como Nubank no muestran la alerta de "app sospechosa". No requiere "Permitir ajustes restringidos".

1. Abre el panel de temas y toca **Doble toque para bloquear** (o haz doble toque en el Inicio).
2. Acepta **Activar administrador de dispositivo** para Omux.
3. Para desinstalar: *Ajustes → Seguridad → Apps de administrador del dispositivo → Omux → Desactivar*.

> Omux solo declara la política `force-lock`: no borra datos, no cambia contraseñas ni lee contenido de pantalla.

## Verificación de integridad (SHA-256)

Compara el hash del APK descargado con el publicado en las notas de cada Release:

```bash
# Linux / macOS
sha256sum Omux.apk
```

```powershell
# Windows (PowerShell)
Get-FileHash .\Omux.apk -Algorithm SHA256
```

## Compilación local (Release)

1. Copia [keystore.properties.example](keystore.properties.example) como `keystore.properties` (ignorado por Git) y completa los datos de tu keystore, o define las variables de entorno `OMUX_STORE_FILE`, `OMUX_STORE_PASSWORD`, `OMUX_KEY_ALIAS` y `OMUX_KEY_PASSWORD`.
2. Compila el APK firmado:

```bash
./gradlew clean assembleRelease
```

El APK firmado se genera en `app/build/outputs/apk/release/app-release.apk`.
