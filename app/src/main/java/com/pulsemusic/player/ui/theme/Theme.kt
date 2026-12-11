package com.pulsemusic.player.ui.theme

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * Premium dark themes. Every screen reads the colors below, so switching a theme recolors
 * the whole app instantly. The chosen theme is remembered.
 */
enum class PulseThemeOption(
    val displayName: String,
    val emoji: String,
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val primary: Color,
    val secondary: Color,
    val glowTop: Color
) {
    NEON_NIGHT("Neon Night", "🌃", Color(0xFF080B14), Color(0xFF111726), Color(0xFF1A2236), Color(0xFF25F4EE), Color(0xFFFE2C55), Color(0xFF141E30)),
    AMOLED_BLACK("AMOLED Black", "🖤", Color(0xFF000000), Color(0xFF0D0D0D), Color(0xFF1A1A1A), Color(0xFFE5E7EB), Color(0xFF22D3EE), Color(0xFF111111)),
    OCEAN_BLUE("Ocean Blue", "🌊", Color(0xFF06111F), Color(0xFF0C1C30), Color(0xFF132A45), Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFF0B2545)),
    ROYAL_PURPLE("Royal Purple", "💜", Color(0xFF0D0717), Color(0xFF181026), Color(0xFF241838), Color(0xFFC084FC), Color(0xFFF472B6), Color(0xFF2A1450)),
    SUNSET_GOLD("Sunset Gold", "🌅", Color(0xFF120A08), Color(0xFF1E1311), Color(0xFF2B1B17), Color(0xFFFFB84D), Color(0xFFFF5E62), Color(0xFF3A1C12)),
    EMERALD("Emerald", "🌿", Color(0xFF04120D), Color(0xFF0A1E17), Color(0xFF123026), Color(0xFF34D399), Color(0xFFA3E635), Color(0xFF0C3326)),
    ROSE_GOLD("Rose Gold", "🌸", Color(0xFF14090D), Color(0xFF211217), Color(0xFF301C23), Color(0xFFFDA4AF), Color(0xFFFBBF24), Color(0xFF3B1622))
}

object PulseThemeState {
    private const val PREFS = "pulse_theme_prefs"
    private const val KEY = "theme"
    private var appContext: Context? = null

    var current by mutableStateOf(PulseThemeOption.NEON_NIGHT)
        private set

    fun init(context: Context) {
        appContext = context.applicationContext
        val saved = appContext!!.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        current = PulseThemeOption.entries.firstOrNull { it.name == saved } ?: PulseThemeOption.NEON_NIGHT
    }

    fun set(option: PulseThemeOption) {
        current = option
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putString(KEY, option.name)?.apply()
    }
}

// Theme-aware colors used across the app (names kept for compatibility).
val PulseCyan: Color get() = PulseThemeState.current.primary
val PulsePink: Color get() = PulseThemeState.current.secondary
val PulseBg: Color get() = PulseThemeState.current.bg
val PulseSurface: Color get() = PulseThemeState.current.surface
val PulseSurfaceAlt: Color get() = PulseThemeState.current.surfaceAlt
val PulseGlowTop: Color get() = PulseThemeState.current.glowTop

@Composable
fun PulseMusicTheme(content: @Composable () -> Unit) {
    val t = PulseThemeState.current
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = t.primary,
            onPrimary = Color(0xFF041C1E),
            secondary = t.secondary,
            onSecondary = Color.White,
            background = t.bg,
            onBackground = Color(0xFFF8FAFC),
            surface = t.surface,
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = t.surfaceAlt,
            onSurfaceVariant = Color(0xFFCBD5E1),
            secondaryContainer = t.primary.copy(alpha = 0.22f),
            onSecondaryContainer = t.primary
        ),
        content = content
    )
}
