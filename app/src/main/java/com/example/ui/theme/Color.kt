package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Light palette: Warm Paper & Electric Cobalt
val LightBg = Color(0xFFF6F4EE)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFECEAE2)
val LightInk = Color(0xFF141926)
val LightMuted = Color(0xFF5D677D)
val LightOutline = Color(0xFFDCD8CC)
val LightPrimary = Color(0xFF1960DE)
val LightPrimaryContainer = Color(0xFFE3ECFF)
val LightOnPrimaryContainer = Color(0xFF0A2B6E)
val LightSecondary = Color(0xFFE07A16)
val LightSecondaryContainer = Color(0xFFFFEBD6)
val LightOnSecondaryContainer = Color(0xFF572B00)
val LightSuccess = Color(0xFF15803D)
val LightSuccessContainer = Color(0xFFDCFCE7)
val LightError = Color(0xFFC83232)

// Dark palette: Midnight Obsidian & Luminous Cobalt
val DarkBg = Color(0xFF0B0F18)
val DarkSurface = Color(0xFF141B29)
val DarkSurfaceVariant = Color(0xFF1D2638)
val DarkInk = Color(0xFFF1F5F9)
val DarkMuted = Color(0xFF94A3B8)
val DarkOutline = Color(0xFF28344B)
val DarkPrimary = Color(0xFF6BA4FF)
val DarkPrimaryContainer = Color(0xFF1A2D52)
val DarkOnPrimaryContainer = Color(0xFFD6E4FF)
val DarkSecondary = Color(0xFFFBBF24)
val DarkSecondaryContainer = Color(0xFF3A2B0A)
val DarkOnSecondaryContainer = Color(0xFFFFE8A3)
val DarkSuccess = Color(0xFF4ADE80)
val DarkSuccessContainer = Color(0xFF123522)
val DarkError = Color(0xFFF87171)

// Schedule accent tag colors
enum class EventColorTag(val key: String, val accentLight: Color, val accentDark: Color) {
    COBALT("cobalt", Color(0xFF1960DE), Color(0xFF6BA4FF)),
    EMERALD("emerald", Color(0xFF10935A), Color(0xFF34D399)),
    AMBER("amber", Color(0xFFD97706), Color(0xFFFBBF24)),
    ROSE("rose", Color(0xFFD9386A), Color(0xFFFB7185)),
    VIOLET("violet", Color(0xFF7C3AED), Color(0xFFA78BFA)),
    TEAL("teal", Color(0xFF0D9488), Color(0xFF2DD4BF));

    fun accent(isDark: Boolean): Color = if (isDark) accentDark else accentLight

    companion object {
        fun fromKey(key: String?): EventColorTag =
            entries.firstOrNull { it.key == key } ?: COBALT
    }
}
