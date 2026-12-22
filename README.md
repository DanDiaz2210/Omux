# Omux

Launcher minimalista para Android inspirado en **Omarchy** y **One Dark Pro**, diseñado para uso ágil con una sola mano, estética limpia y soporte real para perfiles **Personal y Trabajo** en paralelo.

## Descarga directa

- **Último APK firmado:** [Descargar Omux.apk (última versión)](https://github.com/DanDiaz2210/Omux/releases/latest/download/Omux.apk)
- **Checksums SHA-256:** [SHA256SUMS.txt](https://github.com/DanDiaz2210/Omux/releases/latest/download/SHA256SUMS.txt)
- **Todas las versiones y notas:** [GitHub Releases](https://github.com/DanDiaz2210/Omux/releases)

## Funciones principales

- **5 temas integrados estilo Omarchy:** *One Dark Pro* (por defecto), *Everforest*, *Gruvbox Dark*, *Catppuccin Mocha* y *Tokyo Night*, con persistencia en `config.json` y pantalla *edge-to-edge* real (fondo completo detrás de barra de estado y navegación).
- **Dual perfil real (Personal y Trabajo en paralelo):** utiliza `LauncherApps` y `UserManager` para listar y abrir apps de ambos perfiles sin llamar nunca a `requestQuietModeEnabled` ni pausar/desactivar el perfil laboral. Cambio mediante el selector inferior (`1 · Personal` | `2 · Trabajo`) o swipe horizontal tanto en Inicio como dentro del cajón de apps.
- **Personalización visual y accesibilidad:**
  - **Velo sobre el fondo (`0%–100%`):** opacidad del velo detrás del Inicio.
  - **Opacidad de botones y barras (`0%–100%`):** vuelve semitransparentes o totalmente transparentes los recuadros de fecha/batería, botón de tema, barra de búsqueda y pestañas de perfil.
  - **Tamaño de texto e íconos (`80%–140%`):** escala global de tipografía e íconos.
  - **Filas compactas** en favoritos y cajón para aprovechar mejor la pantalla.
- **Fondos minimalistas, galería y blur:**
  - 3 variantes PNG minimalistas integradas por cada tema (*Glow / Viñeta*, *Grid / Terminal*, *Formas / Ondas*).
  - Selección desde **Galería** (`PickVisualMedia`) con selector de destino (**Pantalla principal**, **Pantalla de bloqueo** o **Ambas pantallas**) y soporte para el **fondo real del sistema** (Android / One UI).
  - Desenfoque (`blur` en Android 12+) al abrir el cajón de aplicaciones.
- **Modos de iconos personalizables:** soporte real para **Icon Packs** instalados (`appfilter.xml`), modos sin círculos (**Glifo**, **Contorno**), **`SOFT_DARK`** (colores reales atenuados/suavizados), **Adaptativo al tema**, **Monocromático** y **Original**, con caché local en disco.
- **Gestos y accesos rápidos pensados para una mano:**
  - **Swipe horizontal** en Inicio **y en el cajón de apps** para alternar entre Personal y Trabajo.
  - **Swipe hacia arriba** en Inicio (o tocar **`TODAS`**) para abrir el cajón de apps sin abrir el teclado.
  - **Tocar `Buscar apps (...)`** para abrir el cajón y desplegar automáticamente el teclado listo para filtrar.
  - **Swipe hacia abajo** en el encabezado o desde el centro de la lista (estando en la primera app visible) para cerrar el cajón y volver a Inicio.
  - **Tocar la hora** abre la app de **Reloj / Alarmas** instalada; **tocar la fecha / batería** abre tu **Calendario**.
  - **Doble toque** en el espacio vacío del Inicio para bloquear la pantalla al instante (Administrador de dispositivo, `force-lock`).
- **Pausa selectiva y dotfiles (`config.json`):** cuenta regresiva opcional (por defecto `5s`) solo en paquetes elegidos por ti, además de exportación e importación de `config.json`.

## Requisitos

- **Android 8.0 (API 26)** o superior.
- **Android 12 (API 31)** o superior para el efecto `blur` en el cajón de aplicaciones.

## Instalación desde GitHub Releases

1. Descarga [Omux.apk](https://github.com/DanDiaz2210/Omux/releases/latest/download/Omux.apk) (y opcionalmente [SHA256SUMS.txt](https://github.com/DanDiaz2210/Omux/releases/latest/download/SHA256SUMS.txt)).
2. Verifica opcionalmente el hash **SHA-256** (ver sección siguiente).
3. Abre el archivo `.apk` en tu teléfono Android (o instálalo por ADB con `adb install -r Omux.apk`) y selecciona **Omux** como app de inicio predeterminada en *Ajustes → Aplicaciones → Elegir aplicaciones predeterminadas → App de inicio*.

> **Nota sobre instalación fuera de Google Play:** Al instalar el APK de forma directa, Android o la capa del fabricante pueden pedir habilitar la instalación desde orígenes desconocidos y, en algunos dispositivos (por ejemplo Samsung con **Bloqueo automático** o **Google Play Protect**), confirmar el análisis de seguridad o **Instalar de todas formas** para completar la instalación.

## Bloqueo con doble toque (Administrador de dispositivo)

El doble toque usa el permiso de **Administrador de dispositivo** limitado exclusivamente a `force-lock` (`DevicePolicyManager.lockNow()`). **No usa accesibilidad**, por lo que apps bancarias como Nubank no muestran alertas de seguridad sobre la app y no requiere habilitar *"Permitir ajustes restringidos"*.

1. Abre el panel de temas y toca **Doble toque para bloquear** (o haz doble toque en el espacio vacío del Inicio).
2. Acepta **Activar administrador de dispositivo** para Omux.
3. Para desinstalar Omux en el futuro: *Ajustes → Seguridad → Apps de administrador del dispositivo → Omux → Desactivar*.

> **Nota de Android:** por política del sistema, bloquear la pantalla mediante administrador de dispositivo solicita **PIN o patrón** al desbloquear en lugar de huella dactilar (el botón físico de encendido sigue usando huella con normalidad). Omux no lee contenido de pantalla ni borra datos.

## Verificación de integridad (SHA-256)

Compara el hash del APK descargado con el publicado en `SHA256SUMS.txt`:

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
