package com.kepler.todo.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

data class ColorPreset(
    val id: String,
    val name: String,
    val hex: Color,
    val soft: Color,
    val border: Color,
    val glow: Color,
    val text: Color,
)

private fun rgb(hex: Int, alpha: Float = 1f): Color = Color(
    red = ((hex shr 16) and 0xFF) / 255f,
    green = ((hex shr 8) and 0xFF) / 255f,
    blue = (hex and 0xFF) / 255f,
    alpha = alpha,
)

val COLOR_PRESETS: List<ColorPreset> = listOf(
    ColorPreset("indigo", "Indigo", rgb(0x6366F1), rgb(0x6366F1, 0.16f), rgb(0x6366F1, 0.42f), rgb(0x6366F1, 0.22f), rgb(0xC7D2FE)),
    ColorPreset("celestial", "Celestial", rgb(0x38BDF8), rgb(0x38BDF8, 0.15f), rgb(0x38BDF8, 0.42f), rgb(0x38BDF8, 0.20f), rgb(0xBAE6FD)),
    ColorPreset("quantum", "Quantum", rgb(0xA855F7), rgb(0xA855F7, 0.15f), rgb(0xA855F7, 0.42f), rgb(0xA855F7, 0.22f), rgb(0xE9D5FF)),
    ColorPreset("emerald", "Aurora", rgb(0x34D399), rgb(0x34D399, 0.14f), rgb(0x34D399, 0.40f), rgb(0x34D399, 0.18f), rgb(0xA7F3D0)),
    ColorPreset("solar", "Solar", rgb(0xF59E0B), rgb(0xF59E0B, 0.15f), rgb(0xF59E0B, 0.42f), rgb(0xF59E0B, 0.20f), rgb(0xFDE68A)),
    ColorPreset("nebula", "Nebula", rgb(0xEC4899), rgb(0xEC4899, 0.15f), rgb(0xEC4899, 0.42f), rgb(0xEC4899, 0.20f), rgb(0xFBCFE8)),
    ColorPreset("crimson", "Crimson", rgb(0xF43F5E), rgb(0xF43F5E, 0.15f), rgb(0xF43F5E, 0.42f), rgb(0xF43F5E, 0.20f), rgb(0xFECDD3)),
    ColorPreset("teal", "Lagoon", rgb(0x2DD4BF), rgb(0x2DD4BF, 0.14f), rgb(0x2DD4BF, 0.40f), rgb(0x2DD4BF, 0.18f), rgb(0x99F6E4)),
    ColorPreset("tangerine", "Mars", rgb(0xFB923C), rgb(0xFB923C, 0.15f), rgb(0xFB923C, 0.42f), rgb(0xFB923C, 0.20f), rgb(0xFED7AA)),
    ColorPreset("slate", "Asteroid", rgb(0x94A3B8), rgb(0x94A3B8, 0.14f), rgb(0x94A3B8, 0.36f), rgb(0x94A3B8, 0.14f), rgb(0xE2E8F0)),
)

fun getColor(id: String?): ColorPreset = COLOR_PRESETS.firstOrNull { it.id == id } ?: COLOR_PRESETS[0]

data class StatusMeta(val id: String, val label: String, val colorId: String)
val STATUS_META = listOf(
    StatusMeta("backlog", "Backlog", "slate"),
    StatusMeta("todo", "To Do", "celestial"),
    StatusMeta("in_progress", "In Progress", "indigo"),
    StatusMeta("review", "Review", "quantum"),
    StatusMeta("done", "Done", "emerald"),
)
fun getStatusMeta(id: String): StatusMeta = STATUS_META.firstOrNull { it.id == id } ?: STATUS_META[1]
val STATUS_IDS = STATUS_META.map { it.id }

data class PriorityMeta(val id: String, val label: String, val colorId: String, val rank: Int)
val PRIORITY_META = listOf(
    PriorityMeta("urgent", "Urgent", "crimson", 0),
    PriorityMeta("high", "High", "solar", 1),
    PriorityMeta("medium", "Medium", "celestial", 2),
    PriorityMeta("low", "Low", "slate", 3),
)
fun getPriorityMeta(id: String): PriorityMeta = PRIORITY_META.firstOrNull { it.id == id } ?: PRIORITY_META[2]
val PRIORITY_IDS = PRIORITY_META.map { it.id }

// Core palette (matches the desktop app's deep-space surfaces).
val SpaceBlack = Color(0xFF030712)
val DeepVoid = Color(0xFF020617)
val SurfaceTab = Color(0xFF050811)
val SurfaceSidebar = Color(0xFF060913)
val SurfaceDrawer = Color(0xFF070B14)
val SurfaceField = Color(0xFF0B0F19)
val BorderSlate = Color(0xFF1E293B)
val IndigoAccent = Color(0xFF6366F1)
val IndigoGlow = Color(0xFF818CF8)

private val KeplerColorScheme = darkColorScheme(
    primary = IndigoAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF312E81),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF020617),
    tertiary = Color(0xFFF59E0B),
    background = SpaceBlack,
    onBackground = Color(0xFFF1F5F9),
    surface = SurfaceDrawer,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = SurfaceField,
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainer = Color(0xFF0B0F19),
    surfaceContainerHigh = Color(0xFF111827),
    outline = BorderSlate,
    outlineVariant = Color(0xFF1E293B),
    error = Color(0xFFF43F5E),
    onError = Color.White,
)

@Composable
fun KeplerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = KeplerColorScheme, content = content)
}
