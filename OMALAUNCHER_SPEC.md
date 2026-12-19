# OmarchyLauncher — Especificación Completa para `agy`

## 1. Ubicación y objetivo único de entrega
Crea y organiza **todo el proyecto** dentro de:
`~/projects/omarchy-launcher/`

Tu entregable obligatorio tiene dos cosas:
1. **El proyecto Android completo y organizado**, listo para subirse a GitHub más adelante (incluye `.gitignore` estándar de Android/Gradle para no subir `build/`, `.gradle/` ni binarios pesados; **NO** inicialices repo remoto ni hagas push a GitHub).
2. **El APK debug compilado y verificado** en:
   `~/projects/omarchy-launcher/app/build/outputs/apk/debug/app-debug.apk`

Si el build falla por falta de Android SDK, plataforma, JDK o red: **no finjas éxito**. Muestra el error exacto y el comando mínimo para resolverlo.

Al terminar, respóndeme únicamente con:
- Confirmación de la ruta del proyecto (`~/projects/omarchy-launcher/`).
- Ruta exacta del `.apk` generado.
- Comando `adb install -r ~/projects/omarchy-launcher/app/build/outputs/apk/debug/app-debug.apk`.
- Checklist rápido para mi primera prueba (switcher Personal/Trabajo y los 5 temas).

## 2. Reglas no negociables
- **Dual perfil real (Personal + Trabajo):** Usa `LauncherApps` y `UserManager` para enumerar y lanzar apps de todos los `UserHandle` activos.
- **Cero automatismos de perfil:** NUNCA llames a `requestQuietModeEnabled` ni pauses/desactives el perfil laboral. NUNCA cambies de perfil por hora ni por programación automática.
- **Switcher manual:** Cambio 100% manual desde la parte inferior (`1 · Personal` | `2 · Trabajo`), tiñendo el indicador activo con el acento del tema elegido.
- **Estética Omarchy + One Dark Pro:** Superficies oscuras suaves (no blanco/negro puro), bordes sutiles, tipografía monoespaciada en reloj/estado/etiquetas y filas amplias (>= 52dp) para uso con una mano.
- **Iconos discretos opcionales:** Iconos monocromáticos/desaturados opcionales (`showIcons`) para reconocer apps rápido sin saturar.
- **Fricción selectiva:** Pausa/confirmación opcional (ej. 5 s) SOLO en paquetes listados en `frictionPackages`.
- **Configuración tipo dotfiles:** Lectura/escritura de `config.json` con exportación/importación.

## 3. Estructura de carpetas
```text
~/projects/omarchy-launcher/
├── .gitignore
├── OMARCHY_LAUNCHER_SPEC.md
├── README.md
├── build.gradle.kts
├── settings.gradle.kts
├── app/
│   ├── build.gradle.kts
│   ├── src/main/
│   │   ├── AndroidManifest.xml
│   │   ├── assets/
│   │   │   └── config.default.json
│   │   ├── res/values/
│   │   │   ├── strings.xml
│   │   │   └── themes.xml
│   │   └── java/com/omarchylauncher/
│   │       ├── MainActivity.kt
│   │       ├── model/
│   │       │   ├── ProfileType.kt
│   │       │   ├── LauncherAppItem.kt
│   │       │   └── LauncherConfig.kt
│   │       ├── data/
│   │       │   ├── LauncherAppsRepository.kt
│   │       │   └── ConfigRepository.kt
│   │       ├── ui/theme/
│   │       │   └── Theme.kt
│   │       ├── ui/components/
│   │       │   ├── StatusHeader.kt
│   │       │   ├── ProfileSwitcher.kt
│   │       │   ├── AppRow.kt
│   │       │   └── FrictionDialog.kt
│   │       └── ui/screens/
│   │           ├── HomeScreen.kt
│   │           ├── DrawerScreen.kt
│   │           └── ThemePickerSheet.kt
```

## 4. `.gitignore` requerido (para subir limpio a GitHub después)
Incluye:
- `.gradle/`
- `build/`
- `app/build/`
- `local.properties`
- `.idea/`
- `*.iml`
- `*.keystore`
- `*.jks`

## 5. `app/src/main/assets/config.default.json`
```json
{
  "theme": "ONE_DARK_PRO",
  "showIcons": true,
  "iconAlpha": 0.55,
  "frictionSeconds": 5,
  "pinnedPersonal": [],
  "pinnedWork": [],
  "frictionPackages": []
}
```

## 6. `AndroidManifest.xml` (requisitos clave)
- `MainActivity` con `android:launchMode="singleTask"` y los intent-filters `MAIN` + `LAUNCHER`, `HOME` + `DEFAULT`.
- `<queries>` declarando `<intent><action android:name="android.intent.action.MAIN" /></intent>`.

## 7. `Theme.kt` (5 temas: One Dark Pro, Everforest, Gruvbox Dark, Catppuccin Mocha, Tokyo Night)
```kotlin
package com.omarchylauncher.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class LauncherThemeId(val label: String, val tagline: String) {
    ONE_DARK_PRO("One Dark Pro", "Base equilibrada, cero fatiga"),
    EVERFOREST("Everforest", "Orgánico y cálido para jornadas largas"),
    GRUVBOX_DARK("Gruvbox Dark", "Contraste clásico de terminal"),
    CATPPUCCIN_MOCHA("Catppuccin Mocha", "Oscuro suave con bordes limpios"),
    TOKYO_NIGHT("Tokyo Night", "Frío y nítido para baja luz")
}

@Immutable
data class OmarchyPalette(
    val id: LauncherThemeId,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val border: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val personalAccent: Color,
    val workAccent: Color,
    val frictionAccent: Color,
    val iconTint: Color
) {
    fun toMaterialColorScheme(): ColorScheme = darkColorScheme(
        primary = personalAccent,
        onPrimary = background,
        secondary = workAccent,
        onSecondary = background,
        background = background,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = textMuted,
        outline = border,
        error = frictionAccent,
        onError = background
    )
}

object OmarchyPalettes {
    val OneDarkPro = OmarchyPalette(
        id = LauncherThemeId.ONE_DARK_PRO,
        background = Color(0xFF282C34),
        surface = Color(0xFF21252B),
        surfaceVariant = Color(0xFF323842),
        border = Color(0xFF3E4451),
        textPrimary = Color(0xFFABB2BF),
        textMuted = Color(0xFF5C6370),
        personalAccent = Color(0xFF61AFEF),
        workAccent = Color(0xFFE5C07B),
        frictionAccent = Color(0xFFE06C75),
        iconTint = Color(0xFF9DA5B4)
    )

    val Everforest = OmarchyPalette(
        id = LauncherThemeId.EVERFOREST,
        background = Color(0xFF2D353B),
        surface = Color(0xFF232A2E),
        surfaceVariant = Color(0xFF343F44),
        border = Color(0xFF475258),
        textPrimary = Color(0xFFD3C6AA),
        textMuted = Color(0xFF859289),
        personalAccent = Color(0xFFA7C080),
        workAccent = Color(0xFFE69875),
        frictionAccent = Color(0xFFE67E80),
        iconTint = Color(0xFFB9C4B6)
    )

    val GruvboxDark = OmarchyPalette(
        id = LauncherThemeId.GRUVBOX_DARK,
        background = Color(0xFF282828),
        surface = Color(0xFF1D2021),
        surfaceVariant = Color(0xFF32302F),
        border = Color(0xFF504945),
        textPrimary = Color(0xFFEBDBB2),
        textMuted = Color(0xFF928374),
        personalAccent = Color(0xFF83A598),
        workAccent = Color(0xFFFABD2F),
        frictionAccent = Color(0xFFFB4934),
        iconTint = Color(0xFFD5C4A1)
    )

    val CatppuccinMocha = OmarchyPalette(
        id = LauncherThemeId.CATPPUCCIN_MOCHA,
        background = Color(0xFF1E1E2E),
        surface = Color(0xFF181825),
        surfaceVariant = Color(0xFF313244),
        border = Color(0xFF45475A),
        textPrimary = Color(0xFFCDD6F4),
        textMuted = Color(0xFF7F849C),
        personalAccent = Color(0xFF89B4FA),
        workAccent = Color(0xFFF9E2AF),
        frictionAccent = Color(0xFFF38BA8),
        iconTint = Color(0xFFBAC2DE)
    )

    val TokyoNight = OmarchyPalette(
        id = LauncherThemeId.TOKYO_NIGHT,
        background = Color(0xFF1A1B26),
        surface = Color(0xFF16161E),
        surfaceVariant = Color(0xFF24283B),
        border = Color(0xFF3B4261),
        textPrimary = Color(0xFFC0CAF5),
        textMuted = Color(0xFF565F89),
        personalAccent = Color(0xFF7AA2F7),
        workAccent = Color(0xFFE0AF68),
        frictionAccent = Color(0xFFF7768E),
        iconTint = Color(0xFFA9B1D6)
    )

    val all: List<OmarchyPalette> = listOf(
        OneDarkPro, Everforest, GruvboxDark, CatppuccinMocha, TokyoNight
    )

    fun byId(id: LauncherThemeId): OmarchyPalette = when (id) {
        LauncherThemeId.ONE_DARK_PRO -> OneDarkPro
        LauncherThemeId.EVERFOREST -> Everforest
        LauncherThemeId.GRUVBOX_DARK -> GruvboxDark
        LauncherThemeId.CATPPUCCIN_MOCHA -> CatppuccinMocha
        LauncherThemeId.TOKYO_NIGHT -> TokyoNight
    }
}

val LocalOmarchyPalette = staticCompositionLocalOf { OmarchyPalettes.OneDarkPro }

private val LauncherTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 48.sp, letterSpacing = (-1).sp),
    titleMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 16.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 22.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.6.sp)
)

@Composable
fun OmarchyLauncherTheme(
    themeId: LauncherThemeId = LauncherThemeId.ONE_DARK_PRO,
    content: @Composable () -> Unit
) {
    val palette = OmarchyPalettes.byId(themeId)
    CompositionLocalProvider(LocalOmarchyPalette provides palette) {
        MaterialTheme(
            colorScheme = palette.toMaterialColorScheme(),
            typography = LauncherTypography,
            content = content
        )
    }
}
```

## 8. Criterios de aceptación (MVP v1)
- Todo vive en `~/projects/omarchy-launcher/` con `.gitignore` y `README.md` listos para GitHub (sin hacer push).
- Compila y genera `app/build/outputs/apk/debug/app-debug.apk`.
- Arranca en `ONE_DARK_PRO` con reloj, estado, switcher manual `Personal`/`Trabajo`, 5–7 favoritos y barra inferior de búsqueda/drawer.
- Lista y abre apps de ambos perfiles sin pausar ni desactivar el perfil laboral.
- Cambia entre los 5 temas desde un bottom sheet y persiste en `config.json`.