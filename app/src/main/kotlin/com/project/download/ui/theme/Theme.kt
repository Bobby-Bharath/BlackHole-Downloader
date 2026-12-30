package com.project.download.ui.theme

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.project.download.R
import com.project.download.core.model.DownloadCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED"),
}

enum class AccentPreset(val label: String, val lightHex: Color, val darkHex: Color) {
    SIGNAL("Signal", Color(0xFFC83700), Color(0xFFE04D12)),
    COBALT("Cobalt", Color(0xFF2563EB), Color(0xFF3B82F6)),
    EMERALD("Emerald", Color(0xFF15803D), Color(0xFF22C55E)),
    VIOLET("Violet", Color(0xFF7C3AED), Color(0xFFA78BFA)),
    AMBER("Amber", Color(0xFFB45309), Color(0xFFF59E0B)),
    GRAPHITE("Graphite", Color(0xFF111110), Color(0xFFE5E5E0)),
}

@Immutable
data class AppearanceState(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val accentPreset: AccentPreset = AccentPreset.SIGNAL,
    val compactDensity: Boolean = false,
    val useBinaryUnits: Boolean = false,
)

object AppearanceStore {
    private const val PREFS = "blackhole_appearance"
    private val _state = MutableStateFlow(AppearanceState())
    val state: StateFlow<AppearanceState> = _state.asStateFlow()

    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val mode = runCatching {
            ThemeMode.valueOf(prefs.getString("theme_mode", ThemeMode.LIGHT.name) ?: ThemeMode.LIGHT.name)
        }.getOrDefault(ThemeMode.LIGHT)
        val accent = runCatching {
            AccentPreset.valueOf(prefs.getString("accent_preset", AccentPreset.SIGNAL.name) ?: AccentPreset.SIGNAL.name)
        }.getOrDefault(AccentPreset.SIGNAL)
        _state.value = AppearanceState(
            themeMode = mode,
            accentPreset = accent,
            compactDensity = prefs.getBoolean("compact_density", false),
            useBinaryUnits = prefs.getBoolean("binary_units", false),
        )
    }

    fun update(context: Context, transform: (AppearanceState) -> AppearanceState) {
        val next = transform(_state.value)
        _state.value = next
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("theme_mode", next.themeMode.name)
            .putString("accent_preset", next.accentPreset.name)
            .putBoolean("compact_density", next.compactDensity)
            .putBoolean("binary_units", next.useBinaryUnits)
            .apply()
    }

    fun reset(context: Context) {
        update(context) { AppearanceState() }
    }
}

@Immutable
data class SwissPalette(
    val isLight: Boolean,
    val canvas: Color,
    val glass: Color,
    val glassSubtle: Color,
    val glassStrong: Color,
    val ink: Color,
    val inkMuted: Color,
    val hairline: Color,
    val accent: Color,
    val onAccent: Color,
    val ok: Color,
    val warn: Color,
    val err: Color,
) {
    fun categoryDot(category: DownloadCategory): Color = when (category) {
        DownloadCategory.VIDEO -> if (isLight) Color(0xFF7C3AED) else Color(0xFFA78BFA)
        DownloadCategory.AUDIO -> if (isLight) Color(0xFF0284C7) else Color(0xFF38BDF8)
        DownloadCategory.ARCHIVE -> if (isLight) Color(0xFFB45309) else Color(0xFFFBBF24)
        DownloadCategory.APK -> if (isLight) Color(0xFF15803D) else Color(0xFF4ADE80)
        DownloadCategory.DOCUMENT -> if (isLight) Color(0xFF2563EB) else Color(0xFF60A5FA)
        DownloadCategory.IMAGE -> if (isLight) Color(0xFFDB2777) else Color(0xFFF472B6)
        DownloadCategory.TORRENT -> accent
        DownloadCategory.SUBTITLE -> inkMuted
        DownloadCategory.OTHER -> inkMuted
    }
}

private fun paletteFor(appearance: AppearanceState): SwissPalette {
    val isLight = appearance.themeMode == ThemeMode.LIGHT
    val accent = if (isLight) appearance.accentPreset.lightHex else appearance.accentPreset.darkHex
    val onAccent = if (!isLight && appearance.accentPreset == AccentPreset.GRAPHITE) {
        Color(0xFF111110)
    } else {
        Color.White
    }
    return when (appearance.themeMode) {
        ThemeMode.LIGHT -> SwissPalette(
            isLight = true,
            canvas = Color(0xFFF2F2EE),
            glass = Color(0xCCFFFFFF),
            glassSubtle = Color(0xB8F9F9F6),
            glassStrong = Color(0xF2FFFFFF),
            ink = Color(0xFF111110),
            inkMuted = Color(0xFF575752),
            hairline = Color(0xFFE2E2DC),
            accent = accent,
            onAccent = onAccent,
            ok = Color(0xFF15803D),
            warn = Color(0xFFB45309),
            err = Color(0xFFDC2626),
        )
        ThemeMode.DARK -> SwissPalette(
            isLight = false,
            canvas = Color(0xFF111215),
            glass = Color(0xC21C1E24),
            glassSubtle = Color(0xB816181D),
            glassStrong = Color(0xF01E2027),
            ink = Color(0xFFF3F4F6),
            inkMuted = Color(0xFF9CA3AF),
            hairline = Color(0xFF2B2E38),
            accent = accent,
            onAccent = onAccent,
            ok = Color(0xFF22C55E),
            warn = Color(0xFFF59E0B),
            err = Color(0xFFEF4444),
        )
        ThemeMode.AMOLED -> SwissPalette(
            isLight = false,
            canvas = Color(0xFF000000),
            glass = Color(0xDC0F1014),
            glassSubtle = Color(0xC808090B),
            glassStrong = Color(0xF5111217),
            ink = Color(0xFFFFFFFF),
            inkMuted = Color(0xFF9CA3AF),
            hairline = Color(0xFF24262E),
            accent = accent,
            onAccent = onAccent,
            ok = Color(0xFF22C55E),
            warn = Color(0xFFF59E0B),
            err = Color(0xFFEF4444),
        )
    }
}

val LocalSwissPalette = staticCompositionLocalOf {
    paletteFor(AppearanceState())
}

object BlackHoleTheme {
    val palette: SwissPalette
        @Composable get() = LocalSwissPalette.current
}

@OptIn(ExperimentalTextApi::class)
val ArchivoFontFamily: FontFamily = FontFamily(
    Font(
        resId = R.font.archivo_var,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.archivo_var,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        resId = R.font.archivo_var,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        resId = R.font.archivo_var,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
    Font(
        resId = R.font.archivo_var,
        weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(800)),
    ),
)

val BlackHoleTypography: Typography = Typography(
    displayLarge = TextStyle(fontFamily = ArchivoFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 52.sp, lineHeight = 56.sp, letterSpacing = (-1.6).sp),
    displayMedium = TextStyle(fontFamily = ArchivoFontFamily, fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = (-1.0).sp),
    displaySmall = TextStyle(fontFamily = ArchivoFontFamily, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = (-0.6).sp),
    headlineLarge = TextStyle(fontFamily = ArchivoFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.6).sp),
    headlineMedium = TextStyle(fontFamily = ArchivoFontFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.4).sp),
    headlineSmall = TextStyle(fontFamily = ArchivoFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontFamily = ArchivoFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = ArchivoFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    titleSmall = TextStyle(fontFamily = ArchivoFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
    bodyLarge = TextStyle(fontFamily = ArchivoFontFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = ArchivoFontFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    bodySmall = TextStyle(fontFamily = ArchivoFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = ArchivoFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = ArchivoFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = ArchivoFontFamily, fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 13.sp, letterSpacing = 0.2.sp),
)

@Composable
fun ProjectDownloadTheme(
    appearance: AppearanceState = AppearanceState(),
    content: @Composable () -> Unit,
) {
    val palette = paletteFor(appearance)
    val colorScheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accent.copy(alpha = 0.12f),
            onPrimaryContainer = palette.ink,
            secondary = palette.ink,
            onSecondary = palette.canvas,
            background = palette.canvas,
            onBackground = palette.ink,
            surface = palette.glassStrong,
            onSurface = palette.ink,
            surfaceVariant = palette.glassSubtle,
            onSurfaceVariant = palette.inkMuted,
            outline = palette.hairline,
            error = palette.err,
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accent.copy(alpha = 0.18f),
            onPrimaryContainer = palette.ink,
            secondary = palette.ink,
            onSecondary = palette.canvas,
            background = palette.canvas,
            onBackground = palette.ink,
            surface = palette.glassStrong,
            onSurface = palette.ink,
            surfaceVariant = palette.glassSubtle,
            onSurfaceVariant = palette.inkMuted,
            outline = palette.hairline,
            error = palette.err,
        )
    }

    CompositionLocalProvider(LocalSwissPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BlackHoleTypography,
            content = content,
        )
    }
}
